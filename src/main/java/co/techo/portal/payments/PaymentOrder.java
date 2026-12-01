package co.techo.portal.payments;

import co.techo.portal.web.Violations;

public record PaymentOrder(String invoiceId, Long amount, String method) {

    void verify() {
        new Violations()
                .requireId(invoiceId, "invoiceId")
                .require(amount != null && amount > 0, "amount", "Debe ser un número entero mayor que cero.")
                .requireText(method, "method")
                .verify();
    }
}
