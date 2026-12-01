package co.techo.portal.payments;

public record PaymentConfirmation(Payment payment, InvoiceState invoice, ReceiptState receipt) {

    public record InvoiceState(String status, Long pendingAmount) {
    }

    public record ReceiptState(String id, String number, String status) {
    }
}
