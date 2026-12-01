package co.techo.portal.web;

import co.techo.commons.error.FieldError;
import co.techo.commons.error.ValidationException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

public final class Violations {

    private final List<FieldError> errors = new ArrayList<>();

    public Violations require(boolean satisfied, String field, String message) {
        if (!satisfied) {
            errors.add(new FieldError(field, message));
        }
        return this;
    }

    public Violations requireId(String value, String field) {
        return require(ResourceIds.isValid(value), field, "Debe ser un identificador válido.");
    }

    public Violations requireText(String value, String field) {
        return require(value != null && !value.isBlank(), field, "Es obligatorio.");
    }

    public Violations requireOneOf(String value, Set<String> allowed, String field) {
        return require(value != null && allowed.contains(value), field,
                "Debe ser uno de: " + String.join(", ", allowed.stream().sorted().toList()) + ".");
    }

    public void verify() {
        if (!errors.isEmpty()) {
            throw new ValidationException(errors);
        }
    }
}
