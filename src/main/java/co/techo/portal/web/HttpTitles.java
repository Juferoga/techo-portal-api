package co.techo.portal.web;

import java.util.Map;

public final class HttpTitles {

    private static final Map<Integer, String> TITLES = Map.ofEntries(
            Map.entry(400, "Solicitud incorrecta"),
            Map.entry(401, "No autorizado"),
            Map.entry(403, "Prohibido"),
            Map.entry(404, "No encontrado"),
            Map.entry(405, "Método no permitido"),
            Map.entry(406, "No aceptable"),
            Map.entry(409, "Conflicto"),
            Map.entry(413, "Contenido demasiado grande"),
            Map.entry(415, "Tipo de contenido no admitido"),
            Map.entry(422, "Contenido no procesable"),
            Map.entry(500, "Error interno del servidor"),
            Map.entry(502, "Puerta de enlace incorrecta"),
            Map.entry(503, "Servicio no disponible"));

    private HttpTitles() {
    }

    public static String of(int status) {
        return TITLES.getOrDefault(status, "Error");
    }
}
