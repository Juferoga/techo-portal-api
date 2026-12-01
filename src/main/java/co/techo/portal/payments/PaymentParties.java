package co.techo.portal.payments;

import co.techo.portal.access.Owned;
import co.techo.portal.access.Party;

public record PaymentParties(String id, String tenantUserId, String ownerUserId) implements Owned {

    @Override
    public String userIdFor(Party party) {
        return switch (party) {
            case TENANT -> tenantUserId;
            case OWNER -> ownerUserId;
            case TECHNICIAN -> null;
        };
    }
}
