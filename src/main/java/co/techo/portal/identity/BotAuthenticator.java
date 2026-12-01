package co.techo.portal.identity;

import co.techo.commons.error.UnauthenticatedException;
import co.techo.commons.http.HeaderNames;
import co.techo.commons.identity.UserIdentity;
import co.techo.commons.trace.RequestContext;
import co.techo.portal.access.Caller;
import java.util.Map;

public class BotAuthenticator {

    private final ApiKeyVerifier apiKey;

    public BotAuthenticator(ApiKeyVerifier apiKey) {
        this.apiKey = apiKey;
    }

    public Caller authenticate(HeaderSource headers, RequestContext context) {
        if (!apiKey.matches(headers.single(HeaderNames.API_KEY).orElse(null))) {
            throw new UnauthenticatedException("La llave del bot no es válida.");
        }
        Map<String, String> user = headers.single(HeaderNames.REMOTE_USER)
                .map(value -> Map.of(HeaderNames.REMOTE_USER, value))
                .orElse(Map.of());
        return UserIdentity.from(user::get)
                .map(identity -> Caller.bot(identity.userId(), context))
                .orElseThrow(() -> new UnauthenticatedException("Falta el usuario de la petición del bot."));
    }
}
