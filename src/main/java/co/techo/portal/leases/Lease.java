package co.techo.portal.leases;

import co.techo.portal.access.Owned;
import co.techo.portal.access.Party;

public record Lease(
        String id,
        String unitId,
        String unitCode,
        String buildingName,
        String tenantUserId,
        String ownerUserId,
        Long rentAmount,
        Integer paymentDay,
        String startDate,
        String endDate,
        String status,
        Long version) implements Owned {

    @Override
    public String userIdFor(Party party) {
        return switch (party) {
            case TENANT -> tenantUserId;
            case OWNER -> ownerUserId;
            case TECHNICIAN -> null;
        };
    }
}
