package co.techo.portal.web;

import co.techo.commons.error.NotFoundException;
import java.util.Locale;
import java.util.regex.Pattern;

public final class ResourceIds {

    private static final Pattern UUID = Pattern.compile(
            "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    private ResourceIds() {
    }

    public static boolean isValid(String candidate) {
        return candidate != null && UUID.matcher(candidate).matches();
    }

    public static String fromPath(String candidate) {
        if (!isValid(candidate)) {
            throw notFound();
        }
        return candidate.toLowerCase(Locale.ROOT);
    }

    public static NotFoundException notFound() {
        return new NotFoundException("No encontramos ese recurso.");
    }
}
