package co.techo.portal.access;

import static co.techo.portal.support.Fixtures.ATTACHMENT_ID;
import static co.techo.portal.support.Fixtures.INVOICE_ID;
import static co.techo.portal.support.Fixtures.LEASE_ID;
import static co.techo.portal.support.Fixtures.OWNER;
import static co.techo.portal.support.Fixtures.PAYMENT_ID;
import static co.techo.portal.support.Fixtures.REQUEST_ID;
import static co.techo.portal.support.Fixtures.STRANGER;
import static co.techo.portal.support.Fixtures.TECHNICIAN;
import static co.techo.portal.support.Fixtures.TENANT;
import static co.techo.portal.support.Fixtures.attachment;
import static co.techo.portal.support.Fixtures.balance;
import static co.techo.portal.support.Fixtures.invoiceDetail;
import static co.techo.portal.support.Fixtures.json;
import static co.techo.portal.support.Fixtures.leaseDetail;
import static co.techo.portal.support.Fixtures.object;
import static co.techo.portal.support.Fixtures.paymentWithParties;
import static co.techo.portal.support.Fixtures.receipt;
import static co.techo.portal.support.Fixtures.requestDetail;
import static co.techo.portal.support.Fixtures.uploadTicket;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.techo.portal.support.FakeService.Reply;
import co.techo.portal.support.PortalCall;
import co.techo.portal.support.PortalIntegrationTest;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class OwnershipTest extends PortalIntegrationTest {

    private static final String LOOKUP_REQUEST = "GET /requests/" + REQUEST_ID;

    static Stream<Attempt> foreignAttempts() {
        Function<OwnershipTest, PortalCall> payment = test -> test.post("/payments")
                .asTenant()
                .header("Idempotency-Key", "llave-ajena")
                .json(object("invoiceId", INVOICE_ID, "amount", 1000, "method", "SIMULATED_CASH"));
        Function<OwnershipTest, PortalCall> report = test -> test.post("/maintenance-requests")
                .asTenant()
                .json(object("leaseId", LEASE_ID, "category", "OTHER", "priority", "LOW", "description", "Nada"));
        return Stream.of(
                new Attempt("lease as tenant", test -> test.get("/leases/" + LEASE_ID).asTenant()),
                new Attempt("lease as owner", test -> test.get("/leases/" + LEASE_ID).asOwner()),
                new Attempt("invoice as tenant", test -> test.get("/invoices/" + INVOICE_ID).asTenant()),
                new Attempt("invoice as owner", test -> test.get("/invoices/" + INVOICE_ID).asOwner()),
                new Attempt("payment of an invoice", payment),
                new Attempt("receipt as tenant", test -> test.get("/payments/" + PAYMENT_ID + "/receipt").asTenant()),
                new Attempt("receipt as owner", test -> test.get("/payments/" + PAYMENT_ID + "/receipt").asOwner()),
                new Attempt("request as tenant", test -> test.get("/maintenance-requests/" + REQUEST_ID).asTenant()),
                new Attempt("request as owner", test -> test.get("/maintenance-requests/" + REQUEST_ID).asOwner()),
                new Attempt("request as technician",
                        test -> test.get("/maintenance-requests/" + REQUEST_ID).asTechnician()),
                new Attempt("new request on a lease", report),
                new Attempt("start", test -> test.post("/maintenance-requests/" + REQUEST_ID + "/start")
                        .asTechnician()),
                new Attempt("closure", test -> test.post("/maintenance-requests/" + REQUEST_ID + "/closure")
                        .asTechnician()
                        .json(object("closingNotes", "Listo"))),
                new Attempt("cancellation", test -> test.call("DELETE", "/maintenance-requests/" + REQUEST_ID)
                        .asTenant()),
                new Attempt("report upload", test -> test.post("/uploads").asTenant().json(upload("REPORT"))),
                new Attempt("evidence upload", test -> test.post("/uploads").asTechnician().json(upload("EVIDENCE"))),
                new Attempt("confirmation as tenant", test -> test.confirmation().asTenant()),
                new Attempt("confirmation as technician", test -> test.confirmation().asTechnician()));
    }

    @ParameterizedTest
    @MethodSource("foreignAttempts")
    void aForeignResourceAnswersExactlyLikeAMissingOne(Attempt attempt) {
        PortalCall.Answer missing = attempt.request().apply(this).send();
        giveEverythingTo(STRANGER, STRANGER, STRANGER);

        PortalCall.Answer foreign = attempt.request().apply(this).send();

        assertEquals(404, foreign.status());
        assertEquals(404, missing.status());
        assertEquals(comparable(missing), comparable(foreign));
        assertTrue(!foreign.text().contains(STRANGER) && !missing.text().contains("secret"), foreign::text);
        assertTrue(mutations().isEmpty(), mutations()::toString);
        assertTrue(allCalls().stream().noneMatch(call -> call.startsWith("GET /receipts")
                || call.startsWith("GET /units") || call.startsWith("GET /buildings")), allCalls()::toString);
    }

    @Test
    void eachPartyReadsItsOwnResources() {
        giveEverythingTo(TENANT, OWNER, TECHNICIAN);

        assertEquals(200, get("/leases/" + LEASE_ID).asTenant().send().status());
        assertEquals(200, get("/leases/" + LEASE_ID).asOwner().send().status());
        assertEquals(200, get("/invoices/" + INVOICE_ID).asTenant().send().status());
        assertEquals(200, get("/invoices/" + INVOICE_ID).asOwner().send().status());
        assertEquals(200, get("/payments/" + PAYMENT_ID + "/receipt").asTenant().send().status());
        assertEquals(200, get("/payments/" + PAYMENT_ID + "/receipt").asOwner().send().status());
        assertEquals(200, get("/maintenance-requests/" + REQUEST_ID).asTenant().send().status());
        assertEquals(200, get("/maintenance-requests/" + REQUEST_ID).asOwner().send().status());
        assertEquals(200, get("/maintenance-requests/" + REQUEST_ID).asTechnician().send().status());
    }

    @Test
    void theRightPartyCanActOnItsRequests() {
        giveEverythingTo(TENANT, OWNER, TECHNICIAN);
        Reply updated = Reply.ok(json(requestDetail(TENANT, OWNER, TECHNICIAN)));
        MAINTENANCE.on("POST /requests/" + REQUEST_ID + "/start", updated);
        MAINTENANCE.on("POST /requests/" + REQUEST_ID + "/closure", updated);
        MAINTENANCE.on("DELETE /requests/" + REQUEST_ID, Reply.status(204));
        MAINTENANCE.on("POST /attachments/upload-url", Reply.of(201, json(uploadTicket())));
        CONTRACTS.on("GET /leases/" + LEASE_ID, Reply.ok(json(leaseDetail(TENANT, OWNER))));
        MAINTENANCE.on("POST /requests", Reply.of(201, json(requestDetail(TENANT, OWNER, null))));
        String base = "/maintenance-requests/" + REQUEST_ID;

        assertEquals(200, post(base + "/start").asTechnician().send().status());
        assertEquals(200, post(base + "/closure").asTechnician().json(object("closingNotes", "Listo"))
                .send().status());
        assertEquals(204, call("DELETE", base).asTenant().send().status());
        PortalCall.Answer ticket = post("/uploads").asTenant().json(upload("REPORT")).send();
        assertEquals(201, ticket.status());
        assertEquals(ATTACHMENT_ID, ticket.body().path("attachmentId").asText());
        assertEquals(TENANT, MAINTENANCE.received().getLast().header("Remote-User"));
        assertEquals(201, post("/uploads").asTechnician().json(upload("EVIDENCE")).send().status());
        assertEquals(TECHNICIAN, MAINTENANCE.received().getLast().header("Remote-User"));
        assertEquals(201, post("/maintenance-requests").asTenant()
                .json(object("leaseId", LEASE_ID, "category", "OTHER", "priority", "HIGH",
                        "description", "Puerta", "tenantUserId", STRANGER))
                .send().status());

        String submitted = MAINTENANCE.received().getLast().body();
        assertTrue(submitted.contains("\"tenantUserId\":\"" + TENANT + "\""), submitted);
        assertTrue(!submitted.contains(STRANGER), submitted);
    }

    @Test
    void ownershipOnlyCountsThroughTheMatchingGroup() {
        giveEverythingTo(TENANT, OWNER, TECHNICIAN);

        assertEquals(404, get("/leases/" + LEASE_ID).as(TENANT, "propietarios").send().status());
        assertEquals(404, get("/invoices/" + INVOICE_ID).as(OWNER, "inquilinos").send().status());
        assertEquals(404, get("/maintenance-requests/" + REQUEST_ID).as(TECHNICIAN, "inquilinos").send().status());
        assertEquals(404, post("/payments").as(OWNER, "inquilinos", "propietarios")
                .header("Idempotency-Key", "llave-propietario")
                .json(object("invoiceId", INVOICE_ID, "amount", 1000, "method", "SIMULATED_CASH"))
                .send().status());
        assertEquals(404, post("/maintenance-requests/" + REQUEST_ID + "/start")
                .as(TENANT, "inquilinos", "tecnicos").send().status());
        assertEquals(404, call("DELETE", "/maintenance-requests/" + REQUEST_ID)
                .as(TECHNICIAN, "inquilinos", "tecnicos").send().status());
        assertEquals(404, post("/uploads").as(TENANT, "inquilinos", "tecnicos").json(upload("EVIDENCE"))
                .send().status());
        assertEquals(403, post("/uploads").asTenant().json(upload("EVIDENCE")).send().status());
        assertEquals(403, post("/uploads").asTechnician().json(upload("REPORT")).send().status());
        assertTrue(mutations().isEmpty(), mutations()::toString);
    }

    @Test
    void userIdsAreComparedExactly() {
        giveEverythingTo(TENANT, OWNER, TECHNICIAN);

        assertEquals(404, get("/leases/" + LEASE_ID).as("Inquilino.demo", "inquilinos").send().status());
        assertEquals(404, get("/leases/" + LEASE_ID).as("inquilino.dem", "inquilinos").send().status());
    }

    @Test
    void aResourceWithoutOwnershipDataStaysHidden() {
        MAINTENANCE.on(LOOKUP_REQUEST, Reply.ok(json(requestDetail(TENANT, OWNER, null))));

        assertEquals(404, get("/maintenance-requests/" + REQUEST_ID).asTechnician().send().status());
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc", "..%2F..%2Fadmin", "1-1-1-1-1", LEASE_ID + "%3Fx=1", "%2e%2e"})
    void malformedIdentifiersNeverReachTheServices(String identifier) {
        PortalCall.Answer answer = get("/leases/" + identifier).asTenant().send();

        assertTrue(answer.status() == 404 || answer.status() == 400, answer::text);
        assertTrue(allCalls().isEmpty(), allCalls()::toString);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/%62ot/balance", "/bot;x=1/balance", "/session/../bot/balance"})
    void disguisedBotPathsStillDemandTheKey(String path) {
        PAYMENTS.on("GET /balances/" + TENANT, Reply.ok(json(balance(TENANT))));

        PortalCall.Answer answer = get(path).asTenant().send();

        assertTrue(answer.status() >= 400 && answer.status() < 500, answer::text);
        assertTrue(allCalls().isEmpty(), allCalls()::toString);
    }

    @Test
    void returnsTheShapesOfTheServicesUntouched() throws JsonProcessingException {
        giveEverythingTo(TENANT, OWNER, TECHNICIAN);

        assertShape(leaseDetail(TENANT, OWNER), "/leases/" + LEASE_ID);
        assertShape(invoiceDetail(TENANT, OWNER), "/invoices/" + INVOICE_ID);
        assertShape(requestDetail(TENANT, OWNER, TECHNICIAN), "/maintenance-requests/" + REQUEST_ID);
        assertShape(receipt(), "/payments/" + PAYMENT_ID + "/receipt");
    }

    private void assertShape(Object published, String path) throws JsonProcessingException {
        assertEquals(new ObjectMapper().readTree(json(published)), get(path).asTenant().send().body(), path);
    }

    @Test
    void maintenanceReceivesTheRequestToCheckTheAttachment() {
        giveEverythingTo(TENANT, OWNER, TECHNICIAN);
        String route = "POST /attachments/" + ATTACHMENT_ID + "/confirmation";
        MAINTENANCE.on(route, Reply.of(404, "{\"detail\":\"secret\"}"), Reply.ok(json(attachment("REPORT"))));

        PortalCall.Answer unrelated = confirmation().asTenant().send();
        PortalCall.Answer own = confirmation().asTenant().send();

        assertEquals(404, unrelated.status());
        assertTrue(!unrelated.text().contains("secret"), unrelated::text);
        assertEquals(200, own.status());
        assertEquals(ATTACHMENT_ID, own.body().path("id").asText());
        assertEquals(List.of(route, route), mutations());
        assertEquals(json(object("requestId", REQUEST_ID)), MAINTENANCE.received().getLast().body());
        assertEquals(TENANT, MAINTENANCE.received().getLast().header("Remote-User"));
        assertEquals(200, confirmation().asTechnician().send().status());
        assertEquals(TECHNICIAN, MAINTENANCE.received().getLast().header("Remote-User"));
    }

    private PortalCall confirmation() {
        return post("/uploads/" + ATTACHMENT_ID + "/confirmation").json(object("requestId", REQUEST_ID));
    }

    private static Object upload(String kind) {
        return object("requestId", REQUEST_ID, "kind", kind, "fileName", "foto.png", "contentType", "image/png");
    }

    private static void giveEverythingTo(String tenant, String owner, String technician) {
        CONTRACTS.on("GET /leases/" + LEASE_ID, Reply.ok(json(leaseDetail(tenant, owner))));
        PAYMENTS.on("GET /invoices/" + INVOICE_ID, Reply.ok(json(invoiceDetail(tenant, owner))));
        PAYMENTS.on("GET /payments/" + PAYMENT_ID, Reply.ok(json(paymentWithParties(tenant, owner))));
        PAYMENTS.on("GET /receipts/" + PAYMENT_ID, Reply.ok(json(receipt())));
        MAINTENANCE.on(LOOKUP_REQUEST, Reply.ok(json(requestDetail(tenant, owner, technician))));
    }

    private static ObjectNode comparable(PortalCall.Answer answer) {
        ObjectNode body = (ObjectNode) answer.body();
        body.remove("requestId");
        return body;
    }

    record Attempt(String name, Function<OwnershipTest, PortalCall> request) {

        @Override
        public String toString() {
            return name;
        }
    }
}
