package co.techo.portal.identity;

import co.techo.commons.error.UnauthenticatedException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.function.Function;

@FunctionalInterface
public interface HeaderSource {

    List<String> all(String name);

    static HeaderSource of(HttpServletRequest request) {
        Function<String, List<String>> reader = name -> Collections.list(request.getHeaders(name));
        return reader::apply;
    }

    default Optional<String> single(String name) {
        List<String> values = all(name);
        if (values.size() > 1) {
            throw new UnauthenticatedException("La petición repite una cabecera de autenticación.");
        }
        return values.stream().findFirst();
    }
}
