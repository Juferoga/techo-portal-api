package co.techo.portal.leases;

import co.techo.portal.access.Owned;
import co.techo.portal.access.Party;
import java.util.List;

public record LeaseDetail(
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
        Long version,
        List<Guarantor> guarantors,
        List<Document> documents,
        List<RentChange> rentChanges) implements Owned {

    @Override
    public String userIdFor(Party party) {
        return switch (party) {
            case TENANT -> tenantUserId;
            case OWNER -> ownerUserId;
            case TECHNICIAN -> null;
        };
    }

    public record Guarantor(String fullName, String documentNumber, String phone, String email) {
    }

    public record Document(String id, String kind, String fileName, String createdAt) {
    }

    public record RentChange(Integer ipcYear, String effectiveDate, Long previousAmount, Long newAmount) {
    }
}
