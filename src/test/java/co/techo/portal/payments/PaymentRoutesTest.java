package co.techo.portal.payments;

import static co.techo.portal.support.Fixtures.INVOICE_ID;
import static co.techo.portal.support.Fixtures.OWNER;
import static co.techo.portal.support.Fixtures.PAYMENT_ID;
import static co.techo.portal.support.Fixtures.STRANGER;
import static co.techo.portal.support.Fixtures.TENANT;
import static co.techo.portal.support.Fixtures.invoiceDetail;
import static co.techo.portal.support.Fixtures.json;
import static co.techo.portal.support.Fixtures.object;
import static co.techo.portal.support.Fixtures.paymentConfirmation;
import static co.techo.portal.support.Fixtures.paymentWithParties;
import static co.techo.portal.support.Fixtures.receipt;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.techo.portal.support.FakeService.Received;
import co.techo.portal.support.FakeService.Reply;
import co.techo.portal.support.PortalCall;
import co.techo.portal.support.PortalIntegrationTest;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PaymentRoutesTest extends PortalIntegrationTest {

    private static final String ORDER =
            "{\"invoiceId\":\"" + INVOICE_ID + "\",\"amount\":100000,\"method\":\"SIMULATED_CARD\"}";

    @BeforeEach
    void ownInvoice() {
        PAYMENTS.on("GET /invoices/" + INVOICE_ID, Reply.ok(json(invoiceDetail(TENANT, OWNER))));
        PAYMENTS.on("POST /payments", Reply.of(201, json(paymentConfirmation())));
    }

    @Test
    void forwardsOnlyTheOrderWithTheSameKey() {
        PortalCall.Answer answer = pay("\"8e03978e-40d5-43e8-bc93-6894a57f9324\"", object(
                "invoiceId", INVOICE_ID, "amount", 100000, "method", "SIMULATED_CARD",
                "reference", "inventada", "tenantUserId", STRANGER));

        assertEquals(201, answer.status());
        assertEquals("TECHO-2026-000001", answer.body().path("receipt").path("number").asText());
        assertEquals(750000, answer.body().path("invoice").path("pendingAmount").asInt());
        Received sent = PAYMENTS.received().getLast();
        assertEquals("\"8e03978e-40d5-43e8-bc93-6894a57f9324\"", sent.header("Idempotency-Key"));
        assertEquals(ORDER, sent.body());
    }

    @Test
    void keepsTheStatusOfAReplayedPayment() {
        PAYMENTS.on("POST /payments", Reply.ok(json(paymentConfirmation())));

        assertEquals(200, pay("llave-repetida", ORDER).status());
    }

    @Test
    void retriesAnIdempotentPaymentWithTheSameKey() {
        PAYMENTS.on("POST /payments",
                Reply.status(503), Reply.status(504), Reply.of(201, json(paymentConfirmation())));

        assertEquals(201, pay("llave-estable", ORDER).status());

        List<Received> attempts = PAYMENTS.received().stream().filter(sent -> sent.method().equals("POST")).toList();
        assertEquals(3, attempts.size());
        assertTrue(attempts.stream().allMatch(sent ->
                sent.header("Idempotency-Key").equals("llave-estable") && sent.body().equals(ORDER)));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "\"\""})
    void demandsAUsableIdempotencyKey(String key) {
        PortalCall.Answer answer = pay(key, ORDER);

        assertEquals(400, answer.status());
        assertEquals("Idempotency-Key", answer.body().path("errors").get(0).path("field").asText());
        assertTrue(allCalls().isEmpty(), allCalls()::toString);
    }

    @Test
    void rejectsAMissingRepeatedOrOversizedKey() {
        assertEquals(400, post("/payments").asTenant().json(ORDER).send().status());
        assertEquals(400, post("/payments").asTenant().json(ORDER)
                .header("Idempotency-Key", "una").header("Idempotency-Key", "otra").send().status());
        assertEquals(400, pay("x".repeat(256), ORDER).status());
        assertTrue(allCalls().isEmpty(), allCalls()::toString);
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "{\"invoiceId\":\"" + INVOICE_ID + "\",\"amount\":10.5,\"method\":\"SIMULATED_CARD\"}",
        "{\"invoiceId\":\"" + INVOICE_ID + "\",\"amount\":\"100\",\"method\":\"SIMULATED_CARD\"}",
        "{\"invoiceId\":\"" + INVOICE_ID + "\",\"amount\":0,\"method\":\"SIMULATED_CARD\"}",
        "{\"invoiceId\":\"" + INVOICE_ID + "\",\"amount\":-5,\"method\":\"SIMULATED_CARD\"}",
        "{\"invoiceId\":\"../balances/x\",\"amount\":5,\"method\":\"SIMULATED_CARD\"}",
        "{\"invoiceId\":\"" + INVOICE_ID + "\",\"amount\":5}",
        "{\"invoiceId\":",
        "null"
    })
    void rejectsInvalidOrdersBeforeCallingPayments(String order) {
        PortalCall.Answer answer = pay("llave-invalida", order);

        assertEquals(400, answer.status());
        assertEquals("VALIDATION_ERROR", answer.body().path("code").asText());
        assertTrue(allCalls().isEmpty(), allCalls()::toString);
    }

    @Test
    void forwardsDomainRejectionsWithTheirCodeAndDetail() {
        PAYMENTS.on("POST /payments", Reply.of(422, json(object(
                "type", "about:blank", "title", "x", "status", 422, "code", "AMOUNT_EXCEEDS_BALANCE",
                "detail", "El valor supera el saldo.", "requestId", "interno", "instance", "/interno",
                "errors", List.of(object("field", "amount", "message", "Supera el saldo."))))));

        PortalCall.Answer answer = pay("llave-excedida", ORDER);

        assertEquals(422, answer.status());
        assertEquals("AMOUNT_EXCEEDS_BALANCE", answer.body().path("code").asText());
        assertEquals("El valor supera el saldo.", answer.body().path("detail").asText());
        assertEquals("amount", answer.body().path("errors").get(0).path("field").asText());
        assertEquals("/payments", answer.body().path("instance").asText());
        assertEquals(answer.header("X-Request-Id"), answer.body().path("requestId").asText());
    }

    @Test
    void anInProgressKeyStaysAConflictAndIsNotRetried() {
        PAYMENTS.on("POST /payments", Reply.of(409, "sin cuerpo valido"));

        PortalCall.Answer answer = pay("llave-en-curso", ORDER);

        assertEquals(409, answer.status());
        assertEquals("CONFLICT", answer.body().path("code").asText());
        assertEquals(2, PAYMENTS.received().size());
    }

    @Test
    void omitsTheDownloadUrlUntilTheReceiptIsReady() {
        PAYMENTS.on("GET /payments/" + PAYMENT_ID, Reply.ok(json(paymentWithParties(TENANT, OWNER))));
        PAYMENTS.on("GET /receipts/" + PAYMENT_ID, Reply.ok(json(receipt())));

        PortalCall.Answer answer = get("/payments/" + PAYMENT_ID + "/receipt").asTenant().send();

        assertEquals(200, answer.status());
        assertTrue(answer.body().path("downloadUrl").isMissingNode(), answer::text);
    }

    private PortalCall.Answer pay(String key, Object order) {
        return post("/payments").asTenant().header("Idempotency-Key", key).json(order).send();
    }
}
