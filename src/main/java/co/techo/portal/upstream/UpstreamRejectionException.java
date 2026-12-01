package co.techo.portal.upstream;

import co.techo.commons.error.DomainException;
import co.techo.commons.error.FieldError;
import co.techo.portal.web.HttpTitles;
import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

public class UpstreamRejectionException extends DomainException {

    private static final long serialVersionUID = 1L;
    private static final Pattern CODE = Pattern.compile("[A-Z][A-Z0-9_]{0,63}");
    private static final Map<Integer, String> DEFAULT_CODES =
            Map.of(400, "VALIDATION_ERROR", 409, "CONFLICT", 422, "RULE_VIOLATION");
    private static final String DEFAULT_DETAIL = "No pudimos completar la operación.";

    private UpstreamRejectionException(int status, String code, String detail, List<FieldError> errors) {
        super(status, HttpTitles.of(status), code, detail, errors);
    }

    static boolean covers(int status) {
        return DEFAULT_CODES.containsKey(status);
    }

    static UpstreamRejectionException from(int status, JsonNode problem) {
        String code = problem.path("code").asText("");
        String detail = problem.path("detail").asText("");
        List<FieldError> errors = new ArrayList<>();
        for (JsonNode error : problem.path("errors")) {
            String field = error.path("field").asText("");
            String message = error.path("message").asText("");
            if (!field.isBlank() && !message.isBlank()) {
                errors.add(new FieldError(field, message));
            }
        }
        return new UpstreamRejectionException(
                status,
                CODE.matcher(code).matches() ? code : DEFAULT_CODES.get(status),
                detail.isBlank() ? DEFAULT_DETAIL : detail,
                errors);
    }
}
