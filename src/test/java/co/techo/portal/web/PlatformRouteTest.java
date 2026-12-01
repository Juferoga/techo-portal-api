package co.techo.portal.web;

import static co.techo.portal.support.Fixtures.LEASE_ID;
import static co.techo.portal.support.Fixtures.OWNER;
import static co.techo.portal.support.Fixtures.TENANT;
import static co.techo.portal.support.Fixtures.json;
import static co.techo.portal.support.Fixtures.leaseDetail;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.techo.portal.support.FakeService.Reply;
import co.techo.portal.support.PortalCall;
import co.techo.portal.support.PortalIntegrationTest;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class PlatformRouteTest extends PortalIntegrationTest {

    @Test
    void healthNeedsNoIdentity() {
        PortalCall.Answer answer = get("/health").send();

        assertEquals(200, answer.status());
        assertEquals("{\"status\":\"UP\"}", answer.text());
    }

    @Test
    void exposesPrometheusMetricsForRequestsAndCircuitBreakers() {
        CONTRACTS.on("GET /leases/" + LEASE_ID, Reply.ok(json(leaseDetail(TENANT, OWNER))));
        get("/leases/" + LEASE_ID).asTenant().send();

        PortalCall.Answer answer = get("/metrics").send();

        assertEquals(200, answer.status());
        assertTrue(answer.header("Content-Type").startsWith("text/plain"), answer.header("Content-Type"));
        assertTrue(answer.text().contains("http_server_requests_seconds"));
        assertTrue(answer.text().contains("resilience4j_circuitbreaker_state"));
        assertTrue(answer.text().contains("resilience4j_retry_calls"));
        assertTrue(!answer.text().contains(LEASE_ID) && !answer.text().contains(TENANT));
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "/nada", "/actuator", "/env", "/prometheus", "/health/x", "/metrics/algo", "/metrics/a/b", "/error", "/bot/nada"
    })
    void unknownRoutesAreProblemDetails(String path) {
        PortalCall.Answer answer = get(path).send();

        assertEquals(404, answer.status());
        assertEquals("application/problem+json", answer.header("Content-Type"));
        assertEquals("about:blank", answer.body().path("type").asText());
        assertEquals("No encontrado", answer.body().path("title").asText());
        assertEquals("NOT_FOUND", answer.body().path("code").asText());
        assertEquals(answer.header("X-Request-Id"), answer.body().path("requestId").asText());
        assertTrue(answer.body().path("errors").isArray());
    }

    @ParameterizedTest
    @CsvSource({
        "PUT, /payments, 405, METHOD_NOT_ALLOWED",
        "GET, /telegram-links, 405, METHOD_NOT_ALLOWED"
    })
    void wrongMethodsAreProblemDetails(String method, String path, int status, String code) {
        PortalCall.Answer answer = call(method, path).asTenant().send();

        assertEquals(status, answer.status());
        assertEquals(code, answer.body().path("code").asText());
    }

    @Test
    void bodiesMustBeJson() {
        PortalCall.Answer answer = post("/maintenance-requests").asTenant().raw("text/plain", "{}").send();

        assertEquals(415, answer.status());
        assertEquals("UNSUPPORTED_MEDIA_TYPE", answer.body().path("code").asText());
        assertTrue(allCalls().isEmpty());
    }

    @Test
    void reportsEveryInvalidField() {
        PortalCall.Answer answer = post("/maintenance-requests").asTenant().json("{}").send();

        assertEquals(400, answer.status());
        assertEquals(4, answer.body().path("errors").size());
        assertEquals("/maintenance-requests", answer.body().path("instance").asText());
    }

    @Test
    void replacesAnUnsafeRequestId() {
        PortalCall.Answer answer = get("/health").header("X-Request-Id", "no valido <script>").send();

        assertNotEquals("no valido <script>", answer.header("X-Request-Id"));
        UUID.fromString(answer.header("X-Request-Id"));
    }
}
