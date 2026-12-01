package co.techo.portal.upstream;

import co.techo.commons.http.HeaderNames;
import co.techo.commons.identity.UserIdentity;
import co.techo.commons.paging.Page;
import co.techo.commons.paging.PageRequest;
import co.techo.portal.access.Caller;
import co.techo.portal.web.ResourceIds;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.retry.Retry;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import org.springframework.web.util.UriUtils;

public class UpstreamClient {

    private static final Set<Integer> TRANSIENT_STATUSES = Set.of(429, 502, 503, 504);
    private static final Set<String> DOT_SEGMENTS = Set.of(".", "..");

    private final UpstreamService service;
    private final URI baseUrl;
    private final Map<String, String> credentials;
    private final HttpTransport transport;
    private final CircuitBreaker breaker;
    private final Retry retry;
    private final ObjectMapper json;

    UpstreamClient(
            UpstreamService service,
            URI baseUrl,
            Map<String, String> credentials,
            HttpTransport transport,
            CircuitBreaker breaker,
            Retry retry,
            ObjectMapper json) {
        this.service = service;
        this.baseUrl = baseUrl;
        this.credentials = Map.copyOf(credentials);
        this.transport = transport;
        this.breaker = breaker;
        this.retry = retry;
        this.json = json;
    }

    public <T> T fetch(Caller caller, UpstreamRequest request, Class<T> type) {
        return send(caller, request, type).body();
    }

    public <T> UpstreamReply<T> send(Caller caller, UpstreamRequest request, Class<T> type) {
        HttpTransport.Response response = execute(caller, request);
        return new UpstreamReply<>(response.status(), read(response.body(), json.constructType(type)));
    }

    public void discard(Caller caller, UpstreamRequest request) {
        execute(caller, request);
    }

    public <T> Page<T> fetchPage(
            Caller caller, Map<String, String> filters, PageRequest page, Class<T> itemType, String... path) {
        Map<String, String> query = new LinkedHashMap<>(filters);
        query.put("page", Integer.toString(page.page()));
        query.put("size", Integer.toString(page.size()));
        HttpTransport.Response response = execute(caller, UpstreamRequest.get(query, path));
        UpstreamPage<T> received = read(
                response.body(), json.getTypeFactory().constructParametricType(UpstreamPage.class, itemType));
        if (received.items() == null || received.items().size() > page.size() || received.total() < 0
                || received.items().stream().anyMatch(item -> item == null)) {
            throw new UpstreamFailureException(service.serviceName() + ": malformed page");
        }
        return Page.of(received.items(), page, received.total());
    }

    private HttpTransport.Response execute(Caller caller, UpstreamRequest request) {
        URI uri = target(request);
        byte[] body = serialize(request.body());
        Supplier<HttpTransport.Response> guarded =
                CircuitBreaker.decorateSupplier(breaker, () -> attempt(caller, request, uri, body));
        Supplier<HttpTransport.Response> resilient =
                request.retryable() ? Retry.decorateSupplier(retry, guarded) : guarded;
        HttpTransport.Response response;
        try {
            response = resilient.get();
        } catch (CallNotPermittedException open) {
            throw new UpstreamUnavailableException(service.serviceName() + ": circuit open");
        }
        verify(request, response);
        return response;
    }

    private HttpTransport.Response attempt(Caller caller, UpstreamRequest request, URI uri, byte[] body) {
        HttpTransport.Response response;
        try {
            response = transport.send(request.method(), uri, headers(caller, request), body);
        } catch (IOException failure) {
            throw new UpstreamUnavailableException(
                    service.serviceName() + ": " + failure.getClass().getSimpleName());
        }
        if (TRANSIENT_STATUSES.contains(response.status())) {
            throw new UpstreamUnavailableException(service.serviceName() + ": status " + response.status());
        }
        if (response.status() >= 500) {
            throw new UpstreamFailureException(service.serviceName() + ": status " + response.status());
        }
        return response;
    }

    private void verify(UpstreamRequest request, HttpTransport.Response response) {
        int status = response.status();
        if (status >= 200 && status < 300) {
            return;
        }
        if (status == 404) {
            throw ResourceIds.notFound();
        }
        if (!request.reads() && UpstreamRejectionException.covers(status)) {
            throw UpstreamRejectionException.from(status, problem(response.body()));
        }
        throw new UpstreamFailureException(service.serviceName() + ": unexpected status " + status);
    }

    private JsonNode problem(byte[] body) {
        try {
            return json.readTree(body);
        } catch (IOException unreadable) {
            return json.createObjectNode();
        }
    }

    private Map<String, String> headers(Caller caller, UpstreamRequest request) {
        Map<String, String> headers = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        headers.put("Accept", "application/json");
        headers.put(HeaderNames.TRACEPARENT, caller.context().traceparent().child().value());
        caller.context().tracestate().ifPresent(state -> headers.put(HeaderNames.TRACESTATE, state));
        headers.put(HeaderNames.REQUEST_ID, caller.context().requestId());
        headers.put(HeaderNames.CLIENT, caller.client().value());
        UserIdentity identity = caller.identity();
        putText(headers, HeaderNames.REMOTE_USER, identity.userId());
        putText(headers, HeaderNames.REMOTE_EMAIL, identity.email());
        putText(headers, HeaderNames.REMOTE_NAME, identity.name());
        putText(headers, HeaderNames.REMOTE_GROUPS,
                identity.groups().stream().sorted().collect(Collectors.joining(",")));
        headers.putAll(credentials);
        headers.putAll(request.headers());
        return headers;
    }

    private static void putText(Map<String, String> headers, String name, String value) {
        if (!value.isEmpty()) {
            headers.put(name, value);
        }
    }

    private URI target(UpstreamRequest request) {
        StringBuilder target = new StringBuilder(baseUrl.toString().replaceAll("/+$", ""));
        for (String segment : request.path()) {
            if (segment.isEmpty() || DOT_SEGMENTS.contains(segment)) {
                throw ResourceIds.notFound();
            }
            target.append('/').append(UriUtils.encode(segment, StandardCharsets.UTF_8));
        }
        List<String> parameters = request.query().entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> UriUtils.encode(entry.getKey(), StandardCharsets.UTF_8)
                        + "=" + UriUtils.encode(entry.getValue(), StandardCharsets.UTF_8))
                .toList();
        if (!parameters.isEmpty()) {
            target.append('?').append(String.join("&", parameters));
        }
        return URI.create(target.toString());
    }

    private byte[] serialize(Object body) {
        if (body == null) {
            return null;
        }
        try {
            return json.writeValueAsBytes(body);
        } catch (IOException impossible) {
            throw new UncheckedIOException(impossible);
        }
    }

    private <T> T read(byte[] body, JavaType type) {
        try {
            T value = json.readValue(body, type);
            if (value == null) {
                throw new UpstreamFailureException(service.serviceName() + ": empty response");
            }
            return value;
        } catch (IOException unreadable) {
            throw new UpstreamFailureException(service.serviceName() + ": unreadable response");
        }
    }

    private record UpstreamPage<T>(List<T> items, long total) {
    }
}
