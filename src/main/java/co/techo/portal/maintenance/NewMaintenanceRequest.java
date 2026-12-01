package co.techo.portal.maintenance;

import co.techo.portal.web.Violations;

public record NewMaintenanceRequest(String leaseId, String category, String priority, String description) {

    void verify() {
        new Violations()
                .requireId(leaseId, "leaseId")
                .requireText(category, "category")
                .requireText(priority, "priority")
                .requireText(description, "description")
                .verify();
    }
}
