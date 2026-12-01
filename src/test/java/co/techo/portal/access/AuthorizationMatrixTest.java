package co.techo.portal.access;

import static co.techo.portal.support.Fixtures.ATTACHMENT_ID;
import static co.techo.portal.support.Fixtures.INVOICE_ID;
import static co.techo.portal.support.Fixtures.LEASE_ID;
import static co.techo.portal.support.Fixtures.PAYMENT_ID;
import static co.techo.portal.support.Fixtures.REQUEST_ID;
import static co.techo.portal.support.Fixtures.STRANGER;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.techo.portal.support.FakeService;
import co.techo.portal.support.PortalCall;
import co.techo.portal.support.PortalIntegrationTest;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class AuthorizationMatrixTest extends PortalIntegrationTest {

    private static final String TENANTS = "inquilinos";
    private static final String OWNERS = "propietarios";
    private static final String TECHNICIANS = "tecnicos";

    static Stream<Route> routes() {
        Set<String> everyone = Set.of(TENANTS, OWNERS, TECHNICIANS);
        Set<String> money = Set.of(TENANTS, OWNERS);
        return Stream.of(
                new Route("GET", "/session", everyone),
                new Route("GET", "/home", everyone),
                new Route("GET", "/leases", money),
                new Route("GET", "/leases/" + LEASE_ID, money),
                new Route("GET", "/invoices", money),
                new Route("GET", "/invoices/" + INVOICE_ID, money),
                new Route("POST", "/payments", Set.of(TENANTS)),
                new Route("GET", "/payments/" + PAYMENT_ID + "/receipt", money),
                new Route("GET", "/maintenance-requests", everyone),
                new Route("GET", "/maintenance-requests/" + REQUEST_ID, everyone),
                new Route("POST", "/maintenance-requests", Set.of(TENANTS)),
                new Route("POST", "/maintenance-requests/" + REQUEST_ID + "/start", Set.of(TECHNICIANS)),
                new Route("POST", "/maintenance-requests/" + REQUEST_ID + "/closure", Set.of(TECHNICIANS)),
                new Route("DELETE", "/maintenance-requests/" + REQUEST_ID, Set.of(TENANTS)),
                new Route("POST", "/uploads", Set.of(TENANTS, TECHNICIANS)),
                new Route("POST", "/uploads/" + ATTACHMENT_ID + "/confirmation", Set.of(TENANTS, TECHNICIANS)),
                new Route("POST", "/telegram-links", everyone));
    }

    @ParameterizedTest
    @MethodSource("routes")
    void withoutIdentityEvenTheBotKeyOpensNothing(Route route) {
        PortalCall.Answer answer = prepare(route).header("X-Api-Key", BOT_KEY).send();

        assertEquals(401, answer.status());
        assertEquals("UNAUTHENTICATED", answer.body().path("code").asText());
        assertTrue(allCalls().isEmpty(), allCalls()::toString);
    }

    @ParameterizedTest
    @MethodSource("routes")
    void enforcesTheAllowedGroups(Route route) {
        for (String group : List.of(TENANTS, OWNERS, TECHNICIANS, "admins", "")) {
            services().forEach(FakeService::reset);

            PortalCall.Answer answer = prepare(route).as(STRANGER, group).send();

            if (route.allowed().contains(group)) {
                assertNotEquals(401, answer.status(), group);
                assertNotEquals(403, answer.status(), group);
            } else {
                assertEquals(403, answer.status(), group);
                assertEquals("FORBIDDEN", answer.body().path("code").asText());
                assertTrue(allCalls().isEmpty(), () -> group + " " + allCalls());
            }
        }
    }

    private PortalCall prepare(Route route) {
        PortalCall request = call(route.method(), route.path());
        if (route.method().equals("POST")) {
            request.json("{}").header("Idempotency-Key", "llave-matriz");
        }
        return request;
    }

    record Route(String method, String path, Set<String> allowed) {
    }
}
