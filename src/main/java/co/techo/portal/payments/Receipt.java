package co.techo.portal.payments;

public record Receipt(String id, String paymentId, String number, String status, String downloadUrl) {
}
