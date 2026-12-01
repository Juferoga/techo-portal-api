package co.techo.portal.invoices;

import co.techo.portal.access.Owned;
import co.techo.portal.access.Party;

public record Invoice(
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
        String status) implements Owned {

    @Override
    public String userIdFor(Party party) {
        return switch (party) {
            case TENANT -> tenantUserId;
            case OWNER -> ownerUserId;
            case TECHNICIAN -> null;
        };
    }
}
