package co.techo.portal.maintenance;

import co.techo.portal.web.Violations;

public record ClosureNotes(String closingNotes) {

    void verify() {
        new Violations().requireText(closingNotes, "closingNotes").verify();
    }
}
