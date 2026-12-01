package co.techo.portal.bot;

import static co.techo.portal.support.Fixtures.ATTACHMENT_ID;
import static co.techo.portal.support.Fixtures.LEASE_ID;
import static co.techo.portal.support.Fixtures.OWNER;
import static co.techo.portal.support.Fixtures.REQUEST_ID;
import static co.techo.portal.support.Fixtures.STRANGER;
import static co.techo.portal.support.Fixtures.TENANT;
import static co.techo.portal.support.Fixtures.attachment;
import static co.techo.portal.support.Fixtures.balance;
import static co.techo.portal.support.Fixtures.json;
import static co.techo.portal.support.Fixtures.lease;
import static co.techo.portal.support.Fixtures.leaseDetail;
import static co.techo.portal.support.Fixtures.object;
import static co.techo.portal.support.Fixtures.page;
import static co.techo.portal.support.Fixtures.requestDetail;
import static co.techo.portal.support.Fixtures.uploadTicket;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.techo.portal.support.FakeService.Received;
import co.techo.portal.support.FakeService.Reply;
import co.techo.portal.support.PortalCall;
import co.techo.portal.support.PortalIntegrationTest;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

class BotRoutesTest extends PortalIntegrationTest {

    static Stream<String[]> routes() {
        return Stream.of(
                new String[] {"GET", "/bot/balance"},
                new String[] {"GET", "/bot/leases"},
                new String[] {"POST", "/bot/maintenance-requests"},
                new String[] {"POST", "/bot/uploads"},
                new String[] {"POST", "/bot/uploads/" + ATTACHMENT_ID + "/confirmation"});
    }

    @ParameterizedTest
    @MethodSource("routes")
    void everyRouteDemandsAValidKeyAndAUser(String method, String path) {
        Function<Function<PortalCall, PortalCall>, PortalCall.Answer> attempt = headers -> {
            PortalCall request = call(method, path);
            if (method.equals("POST")) {
                request.json("{}");
            }
            return headers.apply(request).send();
        };

        Stream<PortalCall.Answer> answers = Stream.of(
                attempt.apply(request -> request.header("Remote-User", TENANT)),
                attempt.apply(request -> request.asTenant()),
                attempt.apply(request -> request.header("X-Api-Key", "otra-llave").header("Remote-User", TENANT)),
                attempt.apply(request -> request.header("X-Api-Key", BOT_KEY + "x").header("Remote-User", TENANT)),
                attempt.apply(request -> request.header("X-Api-Key", "").header("Remote-User", TENANT)),
                attempt.apply(request -> request.asBot(TENANT).header("X-Api-Key", BOT_KEY)),
                attempt.apply(request -> request.asBot(TENANT).header("Remote-User", STRANGER)),
                attempt.apply(request -> request.header("X-Api-Key", BOT_KEY)),
                attempt.apply(request -> request.header("X-Api-Key", BOT_KEY).header("Remote-User", "a,b")));

        answers.forEach(answer -> assertEquals(401, answer.status(), answer::text));
        assertTrue(allCalls().isEmpty(), allCalls()::toString);
    }

    @Test
    void balanceBelongsToTheRemoteUserAndTheKeyStaysAtTheEdge() {
        Map<String, Object> published = balance(TENANT);
        published.put("nextDueDate", "2026-12-05");
        PAYMENTS.on("GET /balances/" + TENANT, Reply.ok(json(published)));

        PortalCall.Answer answer = get("/bot/balance")
                .header("X-Api-Key", BOT_KEY)
                .header("Remote-User", TENANT)
                .header("X-Client", "admin")
                .header("Remote-Groups", "admins,propietarios")
                .header("Remote-Email", "ajeno@techo.test")
                .send();

        assertEquals(200, answer.status());
        assertEquals(850000, answer.body().path("pendingAmount").asInt());
        assertEquals(0, answer.body().path("overdueAmount").asInt(-1));
        assertEquals(1, answer.body().path("openInvoices").asInt());
        assertEquals("2026-12-05", answer.body().path("nextDueDate").asText());
        Received sent = PAYMENTS.single();
        assertEquals(TENANT, sent.header("Remote-User"));
        assertEquals("bot", sent.header("X-Client"));
        assertNull(sent.header("X-Api-Key"));
        assertNull(sent.header("Remote-Groups"));
        assertNull(sent.header("Remote-Email"));
    }

    @Test
    void aBalanceOfSomeoneElseIsNeverShown() {
        PAYMENTS.on("GET /balances/" + TENANT, Reply.ok(json(balance(STRANGER))));

        PortalCall.Answer answer = get("/bot/balance").asBot(TENANT).send();

        assertEquals(404, answer.status());
        assertTrue(!answer.text().contains(STRANGER), answer::text);
    }

    @Test
    void theUserIdCannotRewriteTheDownstreamPath() {
        PortalCall.Answer answer = get("/bot/balance").asBot("a/../b;c?d#e").send();

        assertEquals(404, answer.status());
        assertEquals("/balances/a%2F..%2Fb%3Bc%3Fd%23e", PAYMENTS.single().path());
        PAYMENTS.reset();
        assertEquals(404, get("/bot/balance").asBot("..").send().status());
        assertTrue(allCalls().isEmpty(), allCalls()::toString);
    }

    @Test
    void listsOnlyActiveLeasesAsAPlainArray() {
        CONTRACTS.on("GET /leases", Reply.ok(json(page(lease(LEASE_ID, TENANT, OWNER, "2026-01-01")))));

        PortalCall.Answer answer = get("/bot/leases").asBot(TENANT).send();

        assertEquals(200, answer.status());
        assertEquals(LEASE_ID, answer.body().get(0).path("id").asText());
        assertEquals("A-101", answer.body().get(0).path("unitCode").asText());
        assertEquals("Edificio de prueba", answer.body().get(0).path("buildingName").asText());
        assertEquals(Map.of("tenantUserId", TENANT, "status", "ACTIVE", "page", "0", "size", "100"),
                CONTRACTS.single().query());
    }

    @Test
    void createsRequestsWithMediumPriorityForTheRemoteUser() {
        CONTRACTS.on("GET /leases/" + LEASE_ID, Reply.ok(json(leaseDetail(TENANT, OWNER))));
        MAINTENANCE.on("POST /requests", Reply.of(201, json(requestDetail(TENANT, OWNER, null))));

        PortalCall.Answer answer = post("/bot/maintenance-requests")
                .asBot(TENANT)
                .json(object("leaseId", LEASE_ID, "category", "PLUMBING", "description", "Gotea",
                        "priority", "HIGH", "tenantUserId", STRANGER))
                .send();

        assertEquals(201, answer.status());
        assertEquals(REQUEST_ID, answer.body().path("id").asText());
        Received sent = MAINTENANCE.single();
        assertEquals("bot", sent.header("X-Client"));
        assertEquals(
                "{\"leaseId\":\"" + LEASE_ID + "\",\"tenantUserId\":\"" + TENANT
                        + "\",\"category\":\"PLUMBING\",\"priority\":\"MEDIUM\",\"description\":\"Gotea\"}",
                sent.body());
    }

    @Test
    void theBotActsOnlyAsTenant() {
        CONTRACTS.on("GET /leases/" + LEASE_ID, Reply.ok(json(leaseDetail(STRANGER, TENANT))));
        MAINTENANCE.on("GET /requests/" + REQUEST_ID, Reply.ok(json(requestDetail(STRANGER, TENANT, TENANT))));

        assertEquals(404, post("/bot/maintenance-requests").asBot(TENANT)
                .json(object("leaseId", LEASE_ID, "category", "OTHER", "description", "x")).send().status());
        assertEquals(404, post("/bot/uploads").asBot(TENANT).json(upload(null)).send().status());
        assertEquals(404, post("/bot/uploads/" + ATTACHMENT_ID + "/confirmation").asBot(TENANT)
                .json(object("requestId", REQUEST_ID)).send().status());
        assertEquals(403, post("/bot/uploads").asBot(TENANT).json(upload("EVIDENCE")).send().status());
        assertTrue(mutations().isEmpty(), mutations()::toString);
    }

    @Test
    void uploadsAndConfirmsReportsOfItsOwnRequest() {
        MAINTENANCE.on("GET /requests/" + REQUEST_ID, Reply.ok(json(requestDetail(TENANT, OWNER, null))));
        MAINTENANCE.on("POST /attachments/upload-url", Reply.of(201, json(uploadTicket())));
        MAINTENANCE.on("POST /attachments/" + ATTACHMENT_ID + "/confirmation", Reply.ok(json(attachment("REPORT"))));

        PortalCall.Answer ticket = post("/bot/uploads").asBot(TENANT).json(upload(null)).send();

        assertEquals(201, ticket.status());
        assertEquals(ATTACHMENT_ID, ticket.body().path("attachmentId").asText());
        assertTrue(ticket.body().path("uploadUrl").asText().startsWith("https://"));
        assertTrue(MAINTENANCE.received().getLast().body().contains("\"kind\":\"REPORT\""));
        assertEquals(TENANT, MAINTENANCE.received().getLast().header("Remote-User"));
        PortalCall.Answer confirmed = post("/bot/uploads/" + ATTACHMENT_ID + "/confirmation").asBot(TENANT)
                .json(object("requestId", REQUEST_ID)).send();
        assertEquals(200, confirmed.status());
        assertEquals(ATTACHMENT_ID, confirmed.body().path("id").asText());
        assertEquals(json(object("requestId", REQUEST_ID)), MAINTENANCE.received().getLast().body());
        assertEquals("bot", MAINTENANCE.received().getLast().header("X-Client"));
        assertEquals(TENANT, MAINTENANCE.received().getLast().header("Remote-User"));
    }

    private static Object upload(String kind) {
        return object("requestId", REQUEST_ID, "kind", kind, "fileName", "foto.png", "contentType", "image/png");
    }
}
