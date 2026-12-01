package co.techo.portal.maintenance;

import co.techo.portal.access.Owned;
import co.techo.portal.access.Party;
import co.techo.portal.units.UnitLocation;
import co.techo.portal.uploads.Attachment;
import java.util.List;

public record MaintenanceRequestDetail(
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
        String closingNotes,
        List<Attachment> attachments,
        List<StatusChange> history,
        String unitCode,
        String buildingName,
        String buildingAddress) implements Owned {

    MaintenanceRequestDetail locatedAt(UnitLocation location) {
        return new MaintenanceRequestDetail(id, unitId, leaseId, tenantUserId, ownerUserId, technicianUserId,
                category, priority, description, status, channel, createdAt, closedAt, closingNotes, attachments,
                history, location.unitCode(), location.buildingName(), location.buildingAddress());
    }

    @Override
    public String userIdFor(Party party) {
        return switch (party) {
            case TENANT -> tenantUserId;
            case OWNER -> ownerUserId;
            case TECHNICIAN -> technicianUserId;
        };
    }

    public record StatusChange(String fromStatus, String toStatus, String changedBy, String note, String changedAt) {
    }
}
