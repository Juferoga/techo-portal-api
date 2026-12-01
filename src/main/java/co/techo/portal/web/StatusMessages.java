package co.techo.portal.web;

final class StatusMessages {

    private StatusMessages() {
    }

    static String code(int status) {
        return switch (status) {
            case 400 -> "VALIDATION_ERROR";
            case 404 -> "NOT_FOUND";
            case 405 -> "METHOD_NOT_ALLOWED";
            case 406 -> "NOT_ACCEPTABLE";
            case 413 -> "PAYLOAD_TOO_LARGE";
            case 415 -> "UNSUPPORTED_MEDIA_TYPE";
            default -> status < 500 ? "VALIDATION_ERROR" : "INTERNAL_ERROR";
        };
    }

    static String detail(int status) {
        return switch (status) {
            case 404 -> "No encontramos ese recurso.";
            case 405 -> "Esta ruta no admite ese método.";
            case 406 -> "No podemos responder en el formato que pides.";
            case 415 -> "Envía el cuerpo como application/json.";
            default -> status < 500 ? "La solicitud tiene datos no válidos." : "Ocurrió un error inesperado.";
        };
    }
}
