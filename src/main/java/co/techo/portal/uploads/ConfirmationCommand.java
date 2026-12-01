package co.techo.portal.uploads;

import co.techo.portal.web.Violations;

public record ConfirmationCommand(String requestId) {

    void verify() {
        new Violations().requireId(requestId, "requestId").verify();
    }
}
