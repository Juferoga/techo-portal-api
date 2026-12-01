package co.techo.portal.bot;

import co.techo.portal.maintenance.NewMaintenanceRequest;

public record BotMaintenanceRequest(String leaseId, String category, String description) {

    private static final String DEFAULT_PRIORITY = "MEDIUM";

    NewMaintenanceRequest toCommand() {
        return new NewMaintenanceRequest(leaseId, category, DEFAULT_PRIORITY, description);
    }
}
