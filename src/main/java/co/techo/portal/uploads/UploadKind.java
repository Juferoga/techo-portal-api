package co.techo.portal.uploads;

import co.techo.portal.access.Party;
import java.util.Arrays;
import java.util.Set;
import java.util.stream.Collectors;

public enum UploadKind {

    REPORT(Party.TENANT),
    EVIDENCE(Party.TECHNICIAN);

    private final Party author;

    UploadKind(Party author) {
        this.author = author;
    }

    Party author() {
        return author;
    }

    static Set<String> names() {
        return Arrays.stream(values()).map(Enum::name).collect(Collectors.toUnmodifiableSet());
    }
}
