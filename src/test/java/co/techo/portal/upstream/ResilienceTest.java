package co.techo.portal.upstream;

import static co.techo.portal.support.Fixtures.ATTACHMENT_ID;
import static co.techo.portal.support.Fixtures.LEASE_ID;
import static co.techo.portal.support.Fixtures.OWNER;
import static co.techo.portal.support.Fixtures.REQUEST_ID;
import static co.techo.portal.support.Fixtures.TECHNICIAN;
import static co.techo.portal.support.Fixtures.TENANT;
import static co.techo.portal.support.Fixtures.attachment;
import static co.techo.portal.support.Fixtures.json;
import static co.techo.portal.support.Fixtures.leaseDetail;
import static co.techo.portal.support.Fixtures.object;
import static co.techo.portal.support.Fixtures.page;
import static co.techo.portal.support.Fixtures.requestDetail;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.techo.portal.support.FakeService.Reply;
import co.techo.portal.support.PortalCall;
import co.techo.portal.support.PortalIntegrationTest;
import java.time.Duration;
import java.util.function.Function;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class ResilienceTest extends PortalIntegrationTest {

    private static final String LEASE = "GET /leases/" + LEASE_ID;

    @Test
    void retriesTransientFailuresOfReads() {
        CONTRACTS.on(LEASE, Reply.status(503), Reply.status(502), Reply.ok(json(leaseDetail(TENANT, OWNER))));

        assertEquals(200, readLease().status());
        assertEquals(3, CONTRACTS.received().size());
    }

    @Test
    void givesUpAfterTheLastAttempt() {
        CONTRACTS.on(LEASE, Reply.status(503));

        PortalCall.Answer answer = readLease();

        assertEquals(503, answer.status());
        assertEquals("UPSTREAM_ERROR", answer.body().path("code").asText());
        assertEquals("application/problem+json", answer.header("Content-Type"));
        assertEquals(3, CONTRACTS.received().size());
    }

    @ParameterizedTest
    @ValueSource(ints = {500, 400, 401, 403, 302})
    void unexpectedAnswersAreBadGatewayWithoutRetryOrLeaks(int status) {
        CONTRACTS.on(LEASE, Reply.of(status, "{\"detail\":\"traza interna\"}")
                .with("Location", CONTRACTS.url() + "/otro"));

        PortalCall.Answer answer = readLease();

        assertEquals(502, answer.status());
        assertEquals("UPSTREAM_ERROR", answer.body().path("code").asText());
        assertTrue(!answer.text().contains("traza interna"), answer::text);
        assertEquals(1, CONTRACTS.received().size());
    }

    @Test
    void aSlowServiceTimesOut() {
        CONTRACTS.on(LEASE, Reply.ok(json(leaseDetail(TENANT, OWNER))).after(Duration.ofMillis(600)));

        assertEquals(503, readLease().status());
    }

    static Stream<Unsafe> unsafeOperations() {
        String base = "/maintenance-requests/" + REQUEST_ID;
        return Stream.of(
                new Unsafe("POST /requests", test -> test.post("/maintenance-requests").asTenant()
                        .json(object("leaseId", LEASE_ID, "category", "OTHER", "priority", "LOW",
                                "description", "x"))),
                new Unsafe("POST /requests/" + REQUEST_ID + "/start",
                        test -> test.post(base + "/start").asTechnician()),
                new Unsafe("POST /requests/" + REQUEST_ID + "/closure",
                        test -> test.post(base + "/closure").asTechnician().json(object("closingNotes", "x"))),
                new Unsafe("DELETE /requests/" + REQUEST_ID, test -> test.call("DELETE", base).asTenant()),
                new Unsafe("POST /attachments/upload-url", test -> test.post("/uploads").asTenant()
                        .json(object("requestId", REQUEST_ID, "kind", "REPORT", "fileName", "a.png",
                                "contentType", "image/png"))),
                new Unsafe("POST /attachments/" + ATTACHMENT_ID + "/confirmation",
                        test -> test.post("/uploads/" + ATTACHMENT_ID + "/confirmation").asTenant()
                                .json(object("requestId", REQUEST_ID))),
                new Unsafe("POST /link-codes", test -> test.post("/telegram-links").asTenant()));
    }

    @ParameterizedTest
    @MethodSource("unsafeOperations")
    void neverRepeatsOperationsWithoutIdempotency(Unsafe operation) {
        CONTRACTS.on(LEASE, Reply.ok(json(leaseDetail(TENANT, OWNER))));
        MAINTENANCE.on("GET /requests/" + REQUEST_ID,
                Reply.ok(json(requestDetail(TENANT, OWNER, TECHNICIAN, attachment("REPORT")))));
        MAINTENANCE.on(operation.call(), Reply.status(503));
        BOT.on(operation.call(), Reply.status(503));

        PortalCall.Answer answer = operation.request().apply(this).send();

        assertEquals(503, answer.status(), answer::text);
        assertEquals(1, allCalls().stream().filter(operation.call()::equals).count(), allCalls()::toString);
    }

    @Test
    void opensTheCircuitOfTheFailingServiceOnly() {
        CONTRACTS.on(LEASE, Reply.status(500));
        PAYMENTS.on("GET /invoices", Reply.ok(json(page())));
        for (int attempt = 0; attempt < 10; attempt++) {
            assertEquals(502, readLease().status());
        }

        PortalCall.Answer rejected = readLease();

        assertEquals(503, rejected.status());
        assertEquals(10, CONTRACTS.received().size());
        assertEquals(200, get("/invoices").asTenant().send().status());
    }

    @Test
    void clientErrorsDoNotOpenTheCircuit() {
        for (int attempt = 0; attempt < 12; attempt++) {
            assertEquals(404, readLease().status());
        }

        assertEquals(12, CONTRACTS.received().size());
    }

    private PortalCall.Answer readLease() {
        return get("/leases/" + LEASE_ID).asTenant().send();
    }

    record Unsafe(String call, Function<ResilienceTest, PortalCall> request) {

        @Override
        public String toString() {
            return call;
        }
    }
}
