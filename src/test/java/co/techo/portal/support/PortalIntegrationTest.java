package co.techo.portal.support;

import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import java.net.URI;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;

@AutoConfigureObservability(tracing = false)
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "techo.identity.provider=gateway-headers",
            "techo.identity.environment=local",
            "techo.bot.api-key=" + PortalIntegrationTest.BOT_KEY,
            "techo.upstream.request-timeout=400ms",
            "techo.upstream.retry-backoff=5ms",
            "techo.locations.lifetime=0s",
            "logging.level.root=ERROR",
            "logging.level.co.techo.portal.web.CorrelationFilter=INFO"
        })
public abstract class PortalIntegrationTest {

    public static final String BOT_KEY = "llave-de-prueba-del-bot";

    protected static final FakeService CONTRACTS = FakeService.start();
    protected static final FakeService PAYMENTS = FakeService.start();
    protected static final FakeService MAINTENANCE = FakeService.start();
    protected static final FakeService BOT = FakeService.start();

    @LocalServerPort
    protected int port;

    @Autowired
    private CircuitBreakerRegistry breakers;

    @DynamicPropertySource
    static void upstreamUrls(DynamicPropertyRegistry registry) {
        registry.add("techo.upstream.contracts-url", CONTRACTS::url);
        registry.add("techo.upstream.payments-url", PAYMENTS::url);
        registry.add("techo.upstream.maintenance-url", MAINTENANCE::url);
        registry.add("techo.upstream.bot-url", BOT::url);
    }

    @BeforeEach
    void resetDoubles() {
        services().forEach(FakeService::reset);
        breakers.getAllCircuitBreakers().forEach(CircuitBreaker::reset);
    }

    protected static List<FakeService> services() {
        return List.of(CONTRACTS, PAYMENTS, MAINTENANCE, BOT);
    }

    protected static List<String> allCalls() {
        return services().stream().flatMap(service -> service.calls().stream()).toList();
    }

    protected static List<String> mutations() {
        return allCalls().stream().filter(call -> !call.startsWith("GET ")).toList();
    }

    protected PortalCall get(String path) {
        return call("GET", path);
    }

    protected PortalCall post(String path) {
        return call("POST", path);
    }

    protected PortalCall call(String method, String path) {
        return new PortalCall(method, URI.create("http://127.0.0.1:" + port + path));
    }
}
