package co.techo.portal.invoices;

import co.techo.portal.access.Owned;
import co.techo.portal.access.Party;
import co.techo.portal.payments.Payment;
import java.util.List;

public record InvoiceDetail(
        String id,
        String leaseId,
        String unitId,
        String tenantUserId,
        String ownerUserId,
        String period,
        String issueDate,
        String dueDate,
        Long totalAmount,
        Long paidAmount,
        Long pendingAmount,
        String status,
        List<Item> items,
        List<Payment> payments) implements Owned {

    @Override
    public String userIdFor(Party party) {
        return switch (party) {
            case TENANT -> tenantUserId;
            case OWNER -> ownerUserId;
            case TECHNICIAN -> null;
        };
    }

    public record Item(String concept, String description, Long amount) {
    }
}
