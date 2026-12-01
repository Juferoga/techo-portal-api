package co.techo.portal.home;

import static co.techo.portal.support.Fixtures.INVOICE_ID;
import static co.techo.portal.support.Fixtures.LEASE_ID;
import static co.techo.portal.support.Fixtures.OWNER;
import static co.techo.portal.support.Fixtures.REQUEST_ID;
import static co.techo.portal.support.Fixtures.TECHNICIAN;
import static co.techo.portal.support.Fixtures.TENANT;
import static co.techo.portal.support.Fixtures.balance;
import static co.techo.portal.support.Fixtures.invoice;
import static co.techo.portal.support.Fixtures.json;
import static co.techo.portal.support.Fixtures.lease;
import static co.techo.portal.support.Fixtures.maintenanceRequest;
import static co.techo.portal.support.Fixtures.page;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.techo.portal.support.FakeService.Reply;
import co.techo.portal.support.PortalCall;
import co.techo.portal.support.PortalIntegrationTest;
import java.util.Set;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class HomeRouteTest extends PortalIntegrationTest {

    @BeforeEach
    void data() {
        CONTRACTS.on("GET /leases", Reply.ok(json(page(lease(LEASE_ID, TENANT, OWNER, "2026-01-01")))));
        PAYMENTS.on("GET /balances/" + TENANT, Reply.ok(json(balance(TENANT))));
        PAYMENTS.answer("GET /invoices", request -> Reply.ok(json("PENDING".equals(request.query().get("status"))
                ? page(invoice(INVOICE_ID, TENANT, OWNER, "2026-12-05"))
                : page())));
        MAINTENANCE.answer("GET /requests", request -> Reply.ok(json("ASSIGNED".equals(request.query().get("status"))
                ? page(maintenanceRequest(REQUEST_ID, TENANT, OWNER, TECHNICIAN, "2026-12-01T09:00:00-05:00"))
                : page())));
    }

    @Test
    void aTenantSeesBalanceLeasesOpenRequestsAndUnsettledInvoices() {
        PortalCall.Answer answer = get("/home").asTenant().send();

        assertEquals(200, answer.status());
        assertEquals(850000, answer.body().path("balance").path("pendingAmount").asInt());
        assertEquals(1, answer.body().path("leases").size());
        assertEquals(1, answer.body().path("openRequests").size());
        assertEquals(1, answer.body().path("pendingInvoices").size());
        assertEquals(Set.of("OPEN", "ASSIGNED", "IN_PROGRESS"), statuses(MAINTENANCE));
        assertEquals(Set.of("PENDING", "PARTIAL", "OVERDUE"), statuses(PAYMENTS));
        assertEquals("ACTIVE", CONTRACTS.received().getFirst().query().get("status"));
    }

    @Test
    void anOwnerGetsNoBalance() {
        PortalCall.Answer answer = get("/home").asOwner().send();

        assertEquals(200, answer.status());
        assertTrue(answer.body().path("balance").isMissingNode());
        assertEquals(1, answer.body().path("pendingInvoices").size());
        assertTrue(PAYMENTS.calls().stream().noneMatch(call -> call.contains("balances")));
    }

    @Test
    void aTechnicianOnlyGetsAssignedRequests() {
        PortalCall.Answer answer = get("/home").asTechnician().send();

        assertEquals(200, answer.status());
        assertEquals(1, answer.body().path("openRequests").size());
        assertEquals(0, answer.body().path("leases").size());
        assertEquals(0, answer.body().path("pendingInvoices").size());
        assertTrue(CONTRACTS.calls().stream().allMatch(call -> call.startsWith("GET /units/")),
                CONTRACTS.calls()::toString);
        assertTrue(PAYMENTS.received().isEmpty());
        assertTrue(MAINTENANCE.received().stream()
                .allMatch(sent -> TECHNICIAN.equals(sent.query().get("technicianUserId"))));
    }

    @Test
    void doesNotInventEmptyDataWhenAServiceIsDown() {
        PAYMENTS.reset();
        PAYMENTS.answer("GET /balances/" + TENANT, request -> Reply.status(503));

        assertEquals(503, get("/home").asTenant().send().status());
    }

    private static Set<String> statuses(co.techo.portal.support.FakeService service) {
        return service.received().stream()
                .map(sent -> sent.query().get("status"))
                .filter(status -> status != null)
                .collect(Collectors.toSet());
    }
}
