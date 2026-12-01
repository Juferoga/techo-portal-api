package co.techo.portal.web;

import co.techo.commons.http.HeaderNames;
import co.techo.commons.trace.RequestContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.Objects;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationFilter extends OncePerRequestFilter {

    private static final Logger LOG = LoggerFactory.getLogger(CorrelationFilter.class);
    private static final Set<String> SILENT_PATHS = Set.of("/health", "/metrics");
    private static final String ERROR_ROUTE = "/error";
    private static final String UNMATCHED_ROUTE = "unmatched";
    private static final String REQUEST_ID_KEY = "requestId";
    private static final String TRACE_ID_KEY = "traceId";

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        RequestContext context = RequestContexts.of(request);
        response.setHeader(HeaderNames.REQUEST_ID, context.requestId());
        MDC.put(REQUEST_ID_KEY, context.requestId());
        MDC.put(TRACE_ID_KEY, context.traceparent().traceId());
        long start = System.nanoTime();
        boolean completed = false;
        try {
            chain.doFilter(request, response);
            completed = true;
        } finally {
            if (!SILENT_PATHS.contains(request.getRequestURI())) {
                LOG.atInfo()
                        .addKeyValue("method", request.getMethod())
                        .addKeyValue("route", route(request))
                        .addKeyValue(
                                "status",
                                completed ? response.getStatus() : HttpStatus.INTERNAL_SERVER_ERROR.value())
                        .addKeyValue("durationMs", Duration.ofNanos(System.nanoTime() - start).toMillis())
                        .log("Petición atendida");
            }
            MDC.remove(REQUEST_ID_KEY);
            MDC.remove(TRACE_ID_KEY);
        }
    }

    private static String route(HttpServletRequest request) {
        String template = Objects.toString(
                request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE), UNMATCHED_ROUTE);
        return ERROR_ROUTE.equals(template) ? UNMATCHED_ROUTE : template;
    }
}
