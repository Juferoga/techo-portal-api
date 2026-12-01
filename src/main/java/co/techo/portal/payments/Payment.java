package co.techo.portal.payments;

public record Payment(String id, String invoiceId, Long amount, String method, String reference, String paidAt) {
}
