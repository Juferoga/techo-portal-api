package co.techo.portal.web;

import co.techo.commons.error.DomainException;
import co.techo.portal.upstream.UpstreamFailureException;
import co.techo.portal.upstream.UpstreamUnavailableException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.ErrorResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(ApiExceptionHandler.class);
    private static final String UPSTREAM_ERROR = "UPSTREAM_ERROR";

    @ExceptionHandler(DomainException.class)
    ResponseEntity<Map<String, Object>> domain(DomainException failure, HttpServletRequest request) {
        return Problems.respond(failure.toProblemDetails(
                Problems.instance(request.getRequestURI()), RequestContexts.of(request).requestId()));
    }

    @ExceptionHandler(UpstreamUnavailableException.class)
    ResponseEntity<Map<String, Object>> unavailable(UpstreamUnavailableException failure, HttpServletRequest request) {
        LOG.warn("upstream unavailable: {}", failure.getMessage());
        return Problems.respond(Problems.of(503, UPSTREAM_ERROR,
                "Un servicio del que dependemos no está disponible. Intenta de nuevo en un momento.", request));
    }

    @ExceptionHandler(UpstreamFailureException.class)
    ResponseEntity<Map<String, Object>> upstream(UpstreamFailureException failure, HttpServletRequest request) {
        LOG.error("upstream failure: {}", failure.getMessage());
        return Problems.respond(Problems.of(502, UPSTREAM_ERROR,
                "Un servicio del que dependemos respondió con un error.", request));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ResponseEntity<Map<String, Object>> unreadable(HttpServletRequest request) {
        return Problems.respond(Problems.of(400, "VALIDATION_ERROR",
                "El cuerpo de la solicitud no es un JSON válido o tiene tipos incorrectos.", request));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Map<String, Object>> unexpected(Exception failure, HttpServletRequest request) {
        if (failure instanceof ErrorResponse framework) {
            int status = framework.getStatusCode().value();
            return Problems.respond(
                    Problems.of(status, StatusMessages.code(status), StatusMessages.detail(status), request),
                    framework.getHeaders());
        }
        LOG.error("unexpected failure", failure);
        return Problems.respond(Problems.of(500, StatusMessages.code(500), StatusMessages.detail(500), request));
    }
}
