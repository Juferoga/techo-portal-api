package co.techo.portal.identity;

import static co.techo.portal.support.Fixtures.LEASE_ID;
import static co.techo.portal.support.Fixtures.OWNER;
import static co.techo.portal.support.Fixtures.TENANT;
import static co.techo.portal.support.Fixtures.json;
import static co.techo.portal.support.Fixtures.leaseDetail;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.techo.portal.support.FakeService.Received;
import co.techo.portal.support.FakeService.Reply;
import co.techo.portal.support.PortalCall;
import co.techo.portal.support.PortalIntegrationTest;
import java.io.IOException;
import java.net.InetAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class GatewayHeadersRouteTest extends PortalIntegrationTest {

    private static final String TRACE_ID = "4bf92f3577b34da6a3ce929d0e0e4736";
    private static final String PARENT = "00f067aa0ba902b7";

    @Test
    void describesTheSession() {
        PortalCall.Answer answer = get("/session")
                .as(TENANT, "propietarios", "inquilinos")
                .header("Remote-Email", "inquilino.demo@techo.test")
                .header("Remote-Name", "Inquilino Demo")
                .send();

        assertEquals(200, answer.status());
        assertEquals(
                "{\"userId\":\"inquilino.demo\",\"name\":\"Inquilino Demo\",\"email\":\"inquilino.demo@techo.test\","
                        + "\"groups\":[\"inquilinos\",\"propietarios\"]}",
                answer.text());
    }

    @Test
    void keepsNonAsciiNamesAcrossBothHops() throws IOException {
        CONTRACTS.on("GET /leases/" + LEASE_ID, Reply.ok(json(leaseDetail(TENANT, OWNER))));
        String name = "Ángela Ñáñez Óscar Úrsula Édgar Íñigo Peña";

        String response = overTheWire("GET /leases/" + LEASE_ID + " HTTP/1.1\r\nHost: portal\r\n"
                + "Remote-User: " + TENANT + "\r\nRemote-Groups: inquilinos\r\nRemote-Name: " + name
                + "\r\nConnection: close\r\n\r\n");
        String session = overTheWire("GET /session HTTP/1.1\r\nHost: portal\r\nRemote-User: " + TENANT
                + "\r\nRemote-Groups: inquilinos\r\nRemote-Name: " + name + "\r\nConnection: close\r\n\r\n");

        assertTrue(response.startsWith("HTTP/1.1 200"), response);
        assertTrue(session.contains("\"name\":\"" + name + "\""), session);
        assertEquals(name, HeaderText.fromWire(CONTRACTS.single().header("Remote-Name")));
    }

    @Test
    void propagatesValidatedIdentityAndTraceContext() {
        CONTRACTS.on("GET /leases/" + LEASE_ID, Reply.ok(json(leaseDetail(TENANT, OWNER))));

        PortalCall.Answer answer = get("/leases/" + LEASE_ID)
                .asTenant()
                .header("Remote-Email", "inquilino.demo@techo.test")
                .header("traceparent", "00-" + TRACE_ID + "-" + PARENT + "-01")
                .header("tracestate", "techo=uno")
                .header("tracestate", "otro=dos")
                .header("X-Request-Id", "peticion-123")
                .header("X-Client", "bot")
                .header("X-Api-Key", "no-debe-pasar")
                .header("Cookie", "sesion=secreta")
                .header("x-amzn-oidc-data", "ruido")
                .send();

        assertEquals("peticion-123", answer.header("X-Request-Id"));
        Received sent = CONTRACTS.single();
        assertEquals(TENANT, sent.header("Remote-User"));
        assertEquals("inquilinos", sent.header("Remote-Groups"));
        assertEquals("inquilino.demo@techo.test", sent.header("Remote-Email"));
        assertEquals("peticion-123", sent.header("X-Request-Id"));
        assertEquals("web", sent.header("X-Client"));
        assertEquals("techo=uno,otro=dos", sent.header("tracestate"));
        assertTrue(sent.header("traceparent").startsWith("00-" + TRACE_ID + "-"), sent.header("traceparent"));
        assertNotEquals("00-" + TRACE_ID + "-" + PARENT + "-01", sent.header("traceparent"));
        assertNull(sent.header("X-Api-Key"));
        assertNull(sent.header("Cookie"));
        assertNull(sent.header("x-amzn-oidc-data"));
        assertNull(sent.header("Upgrade"));
    }

    @ParameterizedTest
    @CsvSource({"admin", "bot", "job", "inventado"})
    void theBrowserCannotChooseTheClient(String declared) {
        CONTRACTS.on("GET /leases/" + LEASE_ID, Reply.ok(json(leaseDetail(TENANT, OWNER))));

        PortalCall.Answer answer = get("/leases/" + LEASE_ID).asTenant().header("X-Client", declared).send();

        assertEquals("web", CONTRACTS.single().header("X-Client"));
        assertEquals(answer.header("X-Request-Id"), CONTRACTS.single().header("X-Request-Id"));
    }

    @ParameterizedTest
    @CsvSource({"Remote-User, propietario.demo", "Remote-Groups, propietarios", "Remote-Email, a@techo.test"})
    void rejectsRepeatedIdentityHeaders(String header, String value) {
        PortalCall request = get("/session").asTenant().header("Remote-Email", "b@techo.test");

        PortalCall.Answer answer = request.header(header, value).send();

        assertEquals(401, answer.status());
        assertTrue(allCalls().isEmpty());
    }

    @Test
    void ignoresTheAlbTokenAndRejectsAmbiguousUsers() {
        assertEquals(401, get("/session").header("x-amzn-oidc-data", "a.b.c").send().status());
        assertEquals(401, get("/session").as("uno,dos", "inquilinos").send().status());
    }

    private String overTheWire(String request) throws IOException {
        try (Socket socket = new Socket(InetAddress.getLoopbackAddress(), port)) {
            socket.getOutputStream().write(request.getBytes(StandardCharsets.UTF_8));
            return new String(socket.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
