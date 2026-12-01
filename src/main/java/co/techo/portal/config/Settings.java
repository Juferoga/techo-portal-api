package co.techo.portal.config;

import java.net.URI;

public final class Settings {

    private Settings() {
    }

    public static String required(String value, String variable) {
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Falta la variable " + variable);
        }
        return value.strip();
    }

    public static URI requiredHttpUrl(String value, String variable) {
        URI url = URI.create(required(value, variable));
        boolean http = "http".equals(url.getScheme()) || "https".equals(url.getScheme());
        if (!http || url.getHost() == null || url.getQuery() != null || url.getFragment() != null) {
            throw new IllegalStateException("La variable " + variable + " debe ser una URL http o https");
        }
        return url;
    }
}
