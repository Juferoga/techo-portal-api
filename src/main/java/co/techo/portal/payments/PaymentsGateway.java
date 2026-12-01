package co.techo.portal.payments;

import co.techo.commons.paging.Page;
import co.techo.commons.paging.PageRequest;
import co.techo.portal.access.Caller;
import co.techo.portal.invoices.Invoice;
import co.techo.portal.invoices.InvoiceDetail;
import co.techo.portal.upstream.UpstreamClient;
import co.techo.portal.upstream.UpstreamClients;
import co.techo.portal.upstream.UpstreamReply;
import co.techo.portal.upstream.UpstreamRequest;
import co.techo.portal.upstream.UpstreamService;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class PaymentsGateway {

    private static final String INVOICES = "invoices";
    private static final String PAYMENTS = "payments";

    private final UpstreamClient payments;

    public PaymentsGateway(UpstreamClients clients) {
        this.payments = clients.of(UpstreamService.PAYMENTS);
    }

    public Page<Invoice> invoices(Caller caller, Map<String, String> filters, PageRequest page) {
        return payments.fetchPage(caller, filters, page, Invoice.class, INVOICES);
    }

    public InvoiceDetail invoice(Caller caller, String invoiceId) {
        return payments.fetch(caller, UpstreamRequest.get(INVOICES, invoiceId), InvoiceDetail.class);
    }

    UpstreamReply<PaymentConfirmation> register(Caller caller, String idempotencyKey, PaymentOrder order) {
        return payments.send(
                caller, UpstreamRequest.idempotentPost(idempotencyKey, order, PAYMENTS), PaymentConfirmation.class);
    }

    PaymentParties parties(Caller caller, String paymentId) {
        return payments.fetch(caller, UpstreamRequest.get(PAYMENTS, paymentId), PaymentParties.class);
    }

    Receipt receipt(Caller caller, String paymentId) {
        return payments.fetch(caller, UpstreamRequest.get("receipts", paymentId), Receipt.class);
    }

    Balance balance(Caller caller, String tenantUserId) {
        return payments.fetch(caller, UpstreamRequest.get("balances", tenantUserId), Balance.class);
    }
}
