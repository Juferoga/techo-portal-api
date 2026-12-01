package co.techo.portal.support;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;

public final class PortalCall {

    private static final HttpClient CLIENT = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).build();
    private static final ObjectMapper JSON = new ObjectMapper();

    private final String method;
    private final URI uri;
    private final List<String[]> headers = new ArrayList<>();
    private String body;

    PortalCall(String method, URI uri) {
        this.method = method;
        this.uri = uri;
    }

    public PortalCall header(String name, String value) {
        headers.add(new String[] {name, value});
        return this;
    }

    public PortalCall as(String userId, String... groups) {
        header("Remote-User", userId);
        return header("Remote-Groups", String.join(",", groups));
    }

    public PortalCall asTenant() {
        return as(Fixtures.TENANT, "inquilinos");
    }

    public PortalCall asOwner() {
        return as(Fixtures.OWNER, "propietarios");
    }

    public PortalCall asTechnician() {
        return as(Fixtures.TECHNICIAN, "tecnicos");
    }

    public PortalCall asBot(String userId) {
        header("X-Api-Key", PortalIntegrationTest.BOT_KEY);
        header("X-Client", "bot");
        return header("Remote-User", userId);
    }

    public PortalCall json(Object content) {
        return raw("application/json", content instanceof String text ? text : Fixtures.json(content));
    }

    public PortalCall raw(String contentType, String content) {
        body = content;
        return header("Content-Type", contentType);
    }

    public Answer send() {
        HttpRequest.Builder request = HttpRequest.newBuilder(uri).method(method,
                body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        headers.forEach(header -> request.header(header[0], header[1]));
        try {
            HttpResponse<String> response = CLIENT.send(request.build(), HttpResponse.BodyHandlers.ofString());
            return new Answer(response);
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException(interrupted);
        }
    }

    public record Answer(HttpResponse<String> response) {

        public int status() {
            return response.statusCode();
        }

        public String text() {
            return response.body();
        }

        public String header(String name) {
            return response.headers().firstValue(name).orElse(null);
        }

        public JsonNode body() {
            try {
                return JSON.readTree(response.body());
            } catch (IOException failure) {
                throw new UncheckedIOException(failure);
            }
        }
    }
}
