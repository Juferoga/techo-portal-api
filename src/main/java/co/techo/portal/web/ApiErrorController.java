package co.techo.portal.web;

import co.techo.portal.access.PublicAccess;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@PublicAccess
public class ApiErrorController implements ErrorController {

    @RequestMapping("/error")
    ResponseEntity<Map<String, Object>> error(HttpServletRequest request) {
        int status = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE) instanceof Integer reported
                && reported >= 400 && reported <= 599 ? reported : 404;
        return Problems.respond(
                Problems.of(status, StatusMessages.code(status), StatusMessages.detail(status), request));
    }
}
