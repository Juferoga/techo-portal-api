package co.techo.portal.payments;

import co.techo.portal.access.Owned;
import co.techo.portal.access.Party;

public record Balance(
        String tenantUserId, Long pendingAmount, Long overdueAmount, Integer openInvoices, String nextDueDate)
        implements Owned {

    @Override
    public String userIdFor(Party party) {
        return party == Party.TENANT ? tenantUserId : null;
    }
}
