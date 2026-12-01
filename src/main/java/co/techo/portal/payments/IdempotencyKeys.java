package co.techo.portal.payments;

import co.techo.commons.error.FieldError;
import co.techo.commons.error.ValidationException;
import co.techo.commons.http.HeaderNames;
import java.util.List;
import java.util.regex.Pattern;

final class IdempotencyKeys {

    private static final Pattern PRINTABLE = Pattern.compile("[\\x20-\\x7e]{1,255}");

    private IdempotencyKeys() {
    }

    static String require(List<String> received) {
        if (received.size() != 1 || !isUsable(received.getFirst())) {
            throw new ValidationException(List.of(new FieldError(
                    HeaderNames.IDEMPOTENCY_KEY,
                    "Envía una sola llave de idempotencia de hasta 255 caracteres.")));
        }
        return received.getFirst();
    }

    private static boolean isUsable(String key) {
        return PRINTABLE.matcher(key).matches() && !key.replace("\"", "").isBlank();
    }
}
