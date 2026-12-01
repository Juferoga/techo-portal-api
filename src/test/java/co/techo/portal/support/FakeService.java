package co.techo.portal.support;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.stream.Collectors;

public final class FakeService {

    private final HttpServer server;
    private final List<Received> received = new CopyOnWriteArrayList<>();
    private final Map<String, Function<Received, Reply>> routes = new ConcurrentHashMap<>();

    private FakeService(HttpServer server) {
        this.server = server;
    }

    public static FakeService start() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
            FakeService service = new FakeService(server);
            server.createContext("/", service::handle);
            server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
            server.start();
            return service;
        } catch (IOException failure) {
            throw new UncheckedIOException(failure);
        }
    }

    public String url() {
        return "http://" + server.getAddress().getHostString() + ":" + server.getAddress().getPort();
    }

    public void reset() {
        received.clear();
        routes.clear();
    }

    public void on(String route, Reply... replies) {
        AtomicInteger turn = new AtomicInteger();
        routes.put(route, request -> replies[Math.min(turn.getAndIncrement(), replies.length - 1)]);
    }

    public void answer(String route, Function<Received, Reply> responder) {
        routes.put(route, responder);
    }

    public List<Received> received() {
        return new ArrayList<>(received);
    }

    public List<String> calls() {
        return received.stream().map(request -> request.method() + " " + request.path()).toList();
    }

    public Received single() {
        if (received.size() != 1) {
            throw new AssertionError("Expected one call but got " + calls());
        }
        return received.getFirst();
    }

    private void handle(HttpExchange exchange) throws IOException {
        Map<String, List<String>> headers = new LinkedHashMap<>();
        exchange.getRequestHeaders().forEach((name, values) -> headers.put(name.toLowerCase(), List.copyOf(values)));
        Received request = new Received(
                exchange.getRequestMethod(),
                exchange.getRequestURI().getRawPath(),
                exchange.getRequestURI().getRawQuery(),
                headers,
                new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
        received.add(request);
        Function<Received, Reply> route = routes.get(request.method() + " " + request.path());
        Reply reply = route == null ? Reply.of(404, "{\"detail\":\"secret upstream detail\"}") : route.apply(request);
        pause(reply.delay());
        byte[] body = reply.body().getBytes(StandardCharsets.UTF_8);
        reply.headers().forEach(exchange.getResponseHeaders()::add);
        exchange.sendResponseHeaders(reply.status(), body.length == 0 ? -1 : body.length);
        try (OutputStream output = exchange.getResponseBody()) {
            if (reply.drip().isZero()) {
                output.write(body);
            } else {
                for (byte piece : body) {
                    output.write(piece);
                    output.flush();
                    pause(reply.drip());
                }
            }
        } catch (IOException abandoned) {
            exchange.close();
        }
    }

    private static void pause(Duration duration) {
        try {
            Thread.sleep(duration);
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    public record Received(String method, String path, String rawQuery, Map<String, List<String>> headers, String body) {

        public String header(String name) {
            List<String> values = headers.get(name.toLowerCase());
            return values == null ? null : String.join("|", values);
        }

        public Map<String, String> query() {
            if (rawQuery == null) {
                return Map.of();
            }
            return Arrays.stream(rawQuery.split("&"))
                    .map(pair -> pair.split("=", 2))
                    .collect(Collectors.toMap(
                            pair -> URLDecoder.decode(pair[0], StandardCharsets.UTF_8),
                            pair -> URLDecoder.decode(pair[1], StandardCharsets.UTF_8)));
        }
    }

    public record Reply(int status, String body, Map<String, String> headers, Duration delay, Duration drip) {

        public static Reply of(int status, String body) {
            return new Reply(status, body, Map.of("Content-Type", "application/json"), Duration.ZERO, Duration.ZERO);
        }

        public static Reply ok(String body) {
            return of(200, body);
        }

        public static Reply status(int status) {
            return of(status, "");
        }

        public Reply after(Duration wait) {
            return new Reply(status, body, headers, wait, drip);
        }

        public Reply dripping(Duration interval) {
            return new Reply(status, body, headers, delay, interval);
        }

        public Reply with(String name, String value) {
            return new Reply(status, body, Map.of(name, value), delay, drip);
        }
    }
}
