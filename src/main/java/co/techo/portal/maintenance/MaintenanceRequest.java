package co.techo.portal.maintenance;

import co.techo.portal.access.Owned;
import co.techo.portal.access.Party;
import co.techo.portal.units.UnitLocation;

public record MaintenanceRequest(
        String id,
        String unitId,
        String leaseId,
        String tenantUserId,
        String ownerUserId,
        String technicianUserId,
        String category,
        String priority,
        String description,
        String status,
        String channel,
        String createdAt,
        String closedAt,
        String unitCode,
        String buildingName,
        String buildingAddress) implements Owned {

    MaintenanceRequest locatedAt(UnitLocation location) {
        return new MaintenanceRequest(id, unitId, leaseId, tenantUserId, ownerUserId, technicianUserId, category,
                priority, description, status, channel, createdAt, closedAt,
                location.unitCode(), location.buildingName(), location.buildingAddress());
    }

    @Override
    public String userIdFor(Party party) {
        return switch (party) {
            case TENANT -> tenantUserId;
            case OWNER -> ownerUserId;
            case TECHNICIAN -> technicianUserId;
        };
    }
}
