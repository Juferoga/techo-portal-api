package co.techo.portal.upstream;

import co.techo.commons.http.HeaderNames;
import java.util.List;
import java.util.Map;

public record UpstreamRequest(
        String method,
        List<String> path,
        Map<String, String> query,
        Object body,
        Map<String, String> headers,
        boolean retryable) {

    private static final String GET = "GET";
    private static final String POST = "POST";
    private static final String DELETE = "DELETE";

    public UpstreamRequest {
        path = List.copyOf(path);
        query = Map.copyOf(query);
        headers = Map.copyOf(headers);
        boolean safeToRepeat = GET.equals(method)
                || POST.equals(method) && headers.containsKey(HeaderNames.IDEMPOTENCY_KEY);
        if (retryable && !safeToRepeat) {
            throw new IllegalArgumentException("Only GET and idempotent POST requests can be retried");
        }
    }

    public static UpstreamRequest get(String... path) {
        return get(Map.of(), path);
    }

    public static UpstreamRequest get(Map<String, String> query, String... path) {
        return new UpstreamRequest(GET, List.of(path), query, null, Map.of(), true);
    }

    public static UpstreamRequest post(Object body, String... path) {
        return new UpstreamRequest(POST, List.of(path), Map.of(), body, Map.of(), false);
    }

    public static UpstreamRequest idempotentPost(String idempotencyKey, Object body, String... path) {
        return new UpstreamRequest(
                POST, List.of(path), Map.of(), body, Map.of(HeaderNames.IDEMPOTENCY_KEY, idempotencyKey), true);
    }

    public static UpstreamRequest delete(String... path) {
        return new UpstreamRequest(DELETE, List.of(path), Map.of(), null, Map.of(), false);
    }

    public UpstreamRequest withoutRetry() {
        return new UpstreamRequest(method, path, query, body, headers, false);
    }

    public boolean reads() {
        return GET.equals(method);
    }
}
