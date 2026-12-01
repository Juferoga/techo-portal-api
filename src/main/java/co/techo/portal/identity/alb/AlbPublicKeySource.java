package co.techo.portal.identity.alb;

import java.security.interfaces.ECPublicKey;

@FunctionalInterface
public interface AlbPublicKeySource {

    ECPublicKey publicKey(String keyId);
}
