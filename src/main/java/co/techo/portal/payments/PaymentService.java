package co.techo.portal.payments;

import co.techo.portal.access.Caller;
import co.techo.portal.access.Party;
import co.techo.portal.upstream.UpstreamReply;
import org.springframework.stereotype.Service;

@Service
public class PaymentService {

    private final PaymentsGateway payments;

    public PaymentService(PaymentsGateway payments) {
        this.payments = payments;
    }

    public UpstreamReply<PaymentConfirmation> register(Caller caller, String idempotencyKey, PaymentOrder order) {
        order.verify();
        caller.requireOwnership(payments.invoice(caller, order.invoiceId()), Party.TENANT);
        return payments.register(caller, idempotencyKey, order);
    }

    public Receipt receipt(Caller caller, String paymentId) {
        caller.requireOwnership(payments.parties(caller, paymentId), Party.TENANT, Party.OWNER);
        return payments.receipt(caller, paymentId);
    }

    public Balance balance(Caller caller) {
        caller.requireAny(Party.TENANT);
        return caller.requireOwnership(payments.balance(caller, caller.userId()), Party.TENANT);
    }
}
