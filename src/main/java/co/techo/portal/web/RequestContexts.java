package co.techo.portal.web;

import co.techo.commons.http.HeaderNames;
import co.techo.commons.trace.RequestContext;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Collections;
import java.util.List;

public final class RequestContexts {

    private static final String ATTRIBUTE = RequestContexts.class.getName();

    private RequestContexts() {
    }

    public static RequestContext of(HttpServletRequest request) {
        if (request.getAttribute(ATTRIBUTE) instanceof RequestContext context) {
            return context;
        }
        RequestContext context = RequestContext.from(name -> read(request, name));
        request.setAttribute(ATTRIBUTE, context);
        return context;
    }

    private static String read(HttpServletRequest request, String name) {
        if (!HeaderNames.TRACESTATE.equalsIgnoreCase(name)) {
            return request.getHeader(name);
        }
        List<String> values = Collections.list(request.getHeaders(name));
        return values.isEmpty() ? null : String.join(",", values);
    }
}
