package co.techo.portal.identity.alb;

import co.techo.commons.error.UnauthenticatedException;
import co.techo.portal.upstream.HttpTransport;
import co.techo.portal.upstream.UpstreamUnavailableException;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.interfaces.ECPublicKey;
import java.util.Map;

public class HttpAlbPublicKeySource implements AlbPublicKeySource {

    private final URI endpoint;
    private final HttpTransport transport;

    public HttpAlbPublicKeySource(URI endpoint, HttpTransport transport) {
        this.endpoint = endpoint;
        this.transport = transport;
    }

    @Override
    public ECPublicKey publicKey(String keyId) {
        HttpTransport.Response response;
        try {
            response = transport.send("GET", URI.create(endpoint + "/" + keyId), Map.of(), null);
        } catch (IOException failure) {
            throw new UpstreamUnavailableException("alb-public-keys: " + failure.getClass().getSimpleName());
        }
        if (response.status() >= 500 || response.status() == 429) {
            throw new UpstreamUnavailableException("alb-public-keys: status " + response.status());
        }
        if (response.status() != 200) {
            throw rejected();
        }
        try {
            return EcPublicKeys.fromPem(new String(response.body(), StandardCharsets.US_ASCII));
        } catch (GeneralSecurityException | IllegalArgumentException invalid) {
            throw rejected();
        }
    }

    private static UnauthenticatedException rejected() {
        return new UnauthenticatedException("No pudimos validar tu sesión.");
    }
}
