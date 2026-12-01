package co.techo.portal.uploads;

import co.techo.portal.web.Violations;

public record UploadCommand(String requestId, String kind, String fileName, String contentType) {

    public UploadCommand defaultingTo(UploadKind fallback) {
        return kind == null ? new UploadCommand(requestId, fallback.name(), fileName, contentType) : this;
    }

    void verify() {
        new Violations()
                .requireId(requestId, "requestId")
                .requireOneOf(kind, UploadKind.names(), "kind")
                .requireText(fileName, "fileName")
                .requireText(contentType, "contentType")
                .verify();
    }
}
