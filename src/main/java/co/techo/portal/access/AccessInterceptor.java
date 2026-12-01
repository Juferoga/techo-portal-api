package co.techo.portal.access;

import co.techo.commons.error.ForbiddenException;
import co.techo.portal.identity.BotAuthenticator;
import co.techo.portal.identity.HeaderSource;
import co.techo.portal.identity.IdentityResolver;
import co.techo.portal.web.RequestContexts;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class AccessInterceptor implements HandlerInterceptor {

    static final String CALLER_ATTRIBUTE = Caller.class.getName();

    private final IdentityResolver identities;
    private final BotAuthenticator bot;

    public AccessInterceptor(IdentityResolver identities, BotAuthenticator bot) {
        this.identities = identities;
        this.bot = bot;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        if (!(handler instanceof HandlerMethod method) || method.getBeanType().isAnnotationPresent(PublicAccess.class)) {
            return true;
        }
        HeaderSource headers = HeaderSource.of(request);
        if (method.getBeanType().isAnnotationPresent(BotAccess.class)) {
            request.setAttribute(CALLER_ATTRIBUTE, bot.authenticate(headers, RequestContexts.of(request)));
            return true;
        }
        PortalAccess access = method.getMethodAnnotation(PortalAccess.class);
        if (access == null) {
            throw new ForbiddenException("Tu perfil no permite esta operación.");
        }
        Caller caller = Caller.portal(identities.resolve(headers), RequestContexts.of(request));
        caller.requireAny(access.value());
        request.setAttribute(CALLER_ATTRIBUTE, caller);
        return true;
    }
}
