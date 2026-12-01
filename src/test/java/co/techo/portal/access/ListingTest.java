package co.techo.portal.access;

import static co.techo.portal.support.Fixtures.LEASE_ID;
import static co.techo.portal.support.Fixtures.OTHER_ID;
import static co.techo.portal.support.Fixtures.OWNER;
import static co.techo.portal.support.Fixtures.REQUEST_ID;
import static co.techo.portal.support.Fixtures.STRANGER;
import static co.techo.portal.support.Fixtures.TECHNICIAN;
import static co.techo.portal.support.Fixtures.TENANT;
import static co.techo.portal.support.Fixtures.invoice;
import static co.techo.portal.support.Fixtures.json;
import static co.techo.portal.support.Fixtures.lease;
import static co.techo.portal.support.Fixtures.maintenanceRequest;
import static co.techo.portal.support.Fixtures.object;
import static co.techo.portal.support.Fixtures.page;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.techo.portal.support.FakeService.Reply;
import co.techo.portal.support.PortalCall;
import co.techo.portal.support.PortalIntegrationTest;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ListingTest extends PortalIntegrationTest {

    @ParameterizedTest
    @CsvSource({
        "inquilinos, inquilino.demo, tenantUserId",
        "propietarios, propietario.demo, ownerUserId",
        "tecnicos, tecnico.demo, technicianUserId"
    })
    void theOwnershipFilterComesOnlyFromTheIdentity(String group, String userId, String filter) {
        MAINTENANCE.on("GET /requests", Reply.ok(json(object("items", List.of(), "page", 2, "size", 5, "total", 10))));

        PortalCall.Answer answer = get("/maintenance-requests?page=2&size=5&tenantUserId=" + STRANGER
                        + "&ownerUserId=" + STRANGER + "&technicianUserId=" + STRANGER + "&unitId=" + OTHER_ID)
                .as(userId, group)
                .send();

        assertEquals(200, answer.status());
        assertEquals(Map.of(filter, userId, "page", "2", "size", "5"), MAINTENANCE.single().query());
        assertEquals(10, answer.body().path("total").asInt());
        assertEquals(2, answer.body().path("page").asInt());
    }

    @Test
    void invoicesAcceptTheStatusFilter() {
        PAYMENTS.on("GET /invoices", Reply.ok(json(page(invoice(OTHER_ID, TENANT, OWNER, "2026-12-05")))));

        PortalCall.Answer answer = get("/invoices?status=OVERDUE").asTenant().send();

        assertEquals(200, answer.status());
        assertEquals(Map.of("tenantUserId", TENANT, "status", "OVERDUE", "page", "0", "size", "20"),
                PAYMENTS.single().query());
        assertEquals(850000, answer.body().path("items").get(0).path("pendingAmount").asInt());
    }

    @ParameterizedTest
    @CsvSource({"/invoices?status=OTRO", "/invoices?size=101", "/leases?page=-1", "/leases?size=abc"})
    void rejectsInvalidQueriesWithoutCallingServices(String path) {
        PortalCall.Answer answer = get(path).asTenant().send();

        assertEquals(400, answer.status());
        assertEquals("VALIDATION_ERROR", answer.body().path("code").asText());
        assertTrue(allCalls().isEmpty(), allCalls()::toString);
    }

    @Test
    void failsClosedWhenAServiceIgnoresTheOwnershipFilter() {
        CONTRACTS.on("GET /leases", Reply.ok(json(page(
                lease(LEASE_ID, TENANT, OWNER, "2026-01-01"),
                lease(OTHER_ID, STRANGER, OWNER, "2026-01-01")))));

        PortalCall.Answer answer = get("/leases?size=100").asTenant().send();

        assertEquals(502, answer.status());
        assertEquals("UPSTREAM_ERROR", answer.body().path("code").asText());
        assertTrue(!answer.text().contains(STRANGER) && !answer.text().contains(OTHER_ID), answer::text);
    }

    @Test
    void severalRolesSeeTheUnionWithoutDuplicates() {
        String both = "dos.roles";
        Map<String, Object> own = lease(LEASE_ID, both, both, "2026-03-01");
        MAINTENANCE.reset();
        CONTRACTS.answer("GET /leases", request -> Reply.ok(json(request.query().containsKey("tenantUserId")
                ? page(own, lease(OTHER_ID, both, OWNER, "2026-01-01"))
                : page(own, lease(REQUEST_ID, TENANT, both, "2026-06-01")))));

        PortalCall.Answer first = get("/leases?size=2").as(both, "inquilinos", "propietarios").send();
        PortalCall.Answer second = get("/leases?size=2&page=1").as(both, "inquilinos", "propietarios").send();

        assertEquals(3, first.body().path("total").asInt());
        assertEquals(REQUEST_ID, first.body().path("items").get(0).path("id").asText());
        assertEquals(LEASE_ID, first.body().path("items").get(1).path("id").asText());
        assertEquals(1, second.body().path("items").size());
        assertEquals(OTHER_ID, second.body().path("items").get(0).path("id").asText());
    }

    @Test
    void readsEveryPageWhenItHasToMerge() {
        String both = "dos.roles";
        MAINTENANCE.answer("GET /requests", request -> {
            boolean tenant = request.query().containsKey("tenantUserId");
            int number = Integer.parseInt(request.query().get("page"));
            if (!tenant) {
                return Reply.ok(json(page()));
            }
            String id = number == 0 ? LEASE_ID : OTHER_ID;
            return Reply.ok(json(object("items",
                    List.of(maintenanceRequest(id, both, OWNER, TECHNICIAN, "2026-12-0" + (number + 1))),
                    "page", number, "size", 100, "total", 2)));
        });

        PortalCall.Answer answer = get("/maintenance-requests").as(both, "inquilinos", "tecnicos").send();

        assertEquals(2, answer.body().path("total").asInt());
        assertEquals(OTHER_ID, answer.body().path("items").get(0).path("id").asText());
        assertEquals(3, MAINTENANCE.received().size());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "{\"items\":null,\"total\":0}",
        "{\"items\":[null],\"total\":1}",
        "{\"items\":[],\"total\":-1}",
        "no es json"
    })
    void aMalformedPageIsAnUpstreamError(String body) {
        CONTRACTS.on("GET /leases", Reply.ok(body));

        assertEquals(502, get("/leases").asTenant().send().status());
    }
}
