package co.techo.portal.web;

import co.techo.commons.error.FieldError;
import co.techo.commons.error.ProblemDetails;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

final class Problems {

    private Problems() {
    }

    static ProblemDetails of(int status, String code, String detail, HttpServletRequest request) {
        return new ProblemDetails(
                ProblemDetails.BLANK_TYPE,
                HttpTitles.of(status),
                status,
                detail,
                instance(request.getRequestURI()),
                code,
                RequestContexts.of(request).requestId(),
                List.<FieldError>of());
    }

    static ResponseEntity<Map<String, Object>> respond(ProblemDetails problem) {
        return respond(problem, new HttpHeaders());
    }

    static ResponseEntity<Map<String, Object>> respond(ProblemDetails problem, HttpHeaders headers) {
        return ResponseEntity.status(problem.status())
                .headers(headers)
                .contentType(MediaType.parseMediaType(ProblemDetails.MEDIA_TYPE))
                .body(problem.toMap());
    }

    static URI instance(String path) {
        if (path == null) {
            return null;
        }
        try {
            return URI.create(path);
        } catch (IllegalArgumentException malformed) {
            return null;
        }
    }
}
