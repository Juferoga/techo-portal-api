package co.techo.portal.upstream;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import co.techo.portal.support.FakeService;
import co.techo.portal.support.FakeService.Reply;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;

class HttpTransportTest {

    @Test
    void cutsAResponseThatDripsPastTheTotalDeadline() throws IOException {
        FakeService service = FakeService.start();
        service.on("GET /lento", Reply.ok("x".repeat(40)).dripping(Duration.ofMillis(100)));

        try (HttpTransport transport = new HttpTransport(Duration.ofSeconds(1), Duration.ofMillis(300))) {
            assertTimeoutPreemptively(Duration.ofSeconds(2), () -> assertThrows(IOException.class,
                    () -> transport.send("GET", URI.create(service.url() + "/lento"), Map.of(), null)));
        }
    }

    @Test
    void reportsARefusedConnection() throws IOException {
        try (HttpTransport transport = new HttpTransport(Duration.ofSeconds(1), Duration.ofSeconds(1))) {
            assertThrows(IOException.class,
                    () -> transport.send("GET", URI.create("http://127.0.0.1:1/"), Map.of(), null));
        }
    }
}
