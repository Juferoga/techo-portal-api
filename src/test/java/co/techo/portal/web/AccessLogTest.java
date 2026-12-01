package co.techo.portal.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.techo.portal.support.PortalCall;
import co.techo.portal.support.PortalIntegrationTest;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

@ExtendWith(OutputCaptureExtension.class)
class AccessLogTest extends PortalIntegrationTest {

    private static final String SECRET_ID = "00000000-0000-4000-8000-0000000000aa";
    private static final String USER = "persona.reservada";
    private static final Set<String> FORMAT_FIELDS = Set.of(
            "@timestamp", "@version", "message", "logger_name", "thread_name", "level", "level_value");

    @ParameterizedTest
    @CsvSource({
        "GET, /leases/{value}, inquilinos, /leases/{leaseId}, 404",
        "POST, /maintenance-requests/{value}/start, inquilinos, /maintenance-requests/{requestId}/start, 403",
        "POST, /uploads/{value}/confirmation, inquilinos, unmatched, 415",
        "GET, /payments/{value}/receipt, tecnicos, /payments/{paymentId}/receipt, 403",
        "GET, /bot/balance, inquilinos, /bot/balance, 401",
        "GET, /nada/{value}, inquilinos, unmatched, 404",
        "GET, /metrics/{value}, inquilinos, unmatched, 404",
        "GET, /error, inquilinos, unmatched, 404",
        "PUT, /leases/{value}, inquilinos, unmatched, 405"
    })
    void writesOneJsonLinePerRequestWithTheRouteTemplateAndNothingPersonal(
            String method, String path, String group, String route, int status, CapturedOutput output) {
        String requestId = UUID.randomUUID().toString();

        PortalCall.Answer answer = call(method, path.replace("{value}", SECRET_ID) + "?tenantUserId=" + USER)
                .as(USER, group)
                .header("Remote-Email", USER + "@techo.test")
                .header("X-Client", "web")
                .header("X-Request-Id", requestId)
                .send();

        List<JsonNode> lines = linesOf(output, requestId).stream()
                .filter(AccessLogTest::isAccessLine)
                .toList();
        assertEquals(status, answer.status(), answer::text);
        assertEquals(1, lines.size(), output::getOut);
        JsonNode line = lines.getFirst();
        assertEquals(requestId, line.path("requestId").asText());
        assertEquals(method, line.path("method").asText());
        assertEquals(route, line.path("route").asText());
        assertTrue(line.path("status").isIntegralNumber() && line.path("status").asInt() == status);
        assertTrue(line.path("durationMs").isIntegralNumber(), line::toString);
        Set<String> own = new TreeSet<>();
        line.fieldNames().forEachRemaining(own::add);
        own.removeAll(FORMAT_FIELDS);
        assertEquals(Set.of("requestId", "traceId", "method", "route", "status", "durationMs"), own);
        assertFalse(output.getOut().contains(SECRET_ID) || output.getOut().contains(USER), output::getOut);
    }

    @Test
    void logsUploadConfirmationRouteTemplateWhenMediaTypeMatches(CapturedOutput output) {
        String requestId = UUID.randomUUID().toString();

        PortalCall.Answer answer = call("POST", "/uploads/" + SECRET_ID + "/confirmation")
                .as(USER, "propietarios")
                .header("Content-Type", "application/json")
                .header("X-Request-Id", requestId)
                .send();

        List<JsonNode> lines = linesOf(output, requestId).stream()
                .filter(AccessLogTest::isAccessLine)
                .toList();
        assertEquals(403, answer.status(), answer::text);
        assertEquals(1, lines.size(), output::getOut);
        assertEquals("/uploads/{attachmentId}/confirmation", lines.getFirst().path("route").asText());
        assertFalse(output.getOut().contains(SECRET_ID) || output.getOut().contains(USER), output::getOut);
    }

    @Test
    void staysQuietAboutHealthAndMetrics(CapturedOutput output) {
        get("/health").header("X-Request-Id", "sondeo-de-salud").send();
        get("/metrics").header("X-Request-Id", "sondeo-de-metricas").send();
        get("/health/otro").header("X-Request-Id", "no-es-un-sondeo").send();

        assertTrue(linesOf(output, "sondeo-de-salud").isEmpty(), output::getOut);
        assertTrue(linesOf(output, "sondeo-de-metricas").isEmpty(), output::getOut);
        assertEquals(1, linesOf(output, "no-es-un-sondeo").size(), output::getOut);
    }

    private static boolean isAccessLine(JsonNode line) {
        return CorrelationFilter.class.getName().equals(line.path("logger_name").asText());
    }

    private static List<JsonNode> linesOf(CapturedOutput output, String requestId) {
        return output.getOut().lines()
                .filter(line -> line.contains(requestId))
                .map(AccessLogTest::parse)
                .toList();
    }

    private static JsonNode parse(String line) {
        try {
            return new ObjectMapper().readTree(line);
        } catch (JsonProcessingException failure) {
            throw new AssertionError("La línea no es JSON: " + line, failure);
        }
    }
}
