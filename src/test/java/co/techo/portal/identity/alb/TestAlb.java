package co.techo.portal.identity.alb;

import static co.techo.portal.support.Fixtures.json;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.security.interfaces.ECPublicKey;
import java.security.spec.ECGenParameterSpec;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

final class TestAlb {

    static final String ARN =
            "arn:aws:elasticloadbalancing:us-east-1:000000000000:loadbalancer/app/techo-prueba/0123456789abcdef";
    static final String ISSUER = "https://auth.techo.test";
    static final String CLIENT = "alb-portal";
    static final String KEY_ID = "0f8fad5b-d9cb-469f-a165-70867728950e";

    private final KeyPair keys;

    private TestAlb(KeyPair keys) {
        this.keys = keys;
    }

    static TestAlb create() {
        return new TestAlb(keyPair("secp256r1"));
    }

    static KeyPair keyPair(String curve) {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("EC");
            generator.initialize(new ECGenParameterSpec(curve));
            return generator.generateKeyPair();
        } catch (GeneralSecurityException failure) {
            throw new IllegalStateException(failure);
        }
    }

    ECPublicKey publicKey() {
        return (ECPublicKey) keys.getPublic();
    }

    static String pem(KeyPair pair) {
        return "-----BEGIN PUBLIC KEY-----\n"
                + Base64.getMimeEncoder(64, new byte[] {'\n'}).encodeToString(pair.getPublic().getEncoded())
                + "\n-----END PUBLIC KEY-----\n";
    }

    String pem() {
        return pem(keys);
    }

    static Map<String, Object> header() {
        Map<String, Object> header = new LinkedHashMap<>();
        header.put("alg", "ES256");
        header.put("kid", KEY_ID);
        header.put("signer", ARN);
        header.put("iss", ISSUER);
        header.put("client", CLIENT);
        header.put("exp", Instant.now().getEpochSecond() + 120);
        return header;
    }

    static Map<String, Object> claims() {
        Map<String, Object> claims = new LinkedHashMap<>();
        claims.put("sub", "d2a8c7a4-5d0f-4a3e-9d55-0c9a2f6b1e01");
        claims.put("preferred_username", "inquilino.demo");
        claims.put("name", "Inés Muñoz Demo");
        claims.put("email", "inquilino.demo@techo.test");
        claims.put("groups", List.of("inquilinos"));
        return claims;
    }

    String token() {
        return sign(header(), claims());
    }

    String sign(Map<String, Object> header, Map<String, Object> claims) {
        return signText(json(header), json(claims));
    }

    String signText(String header, String claims) {
        String content = encode(header.getBytes(StandardCharsets.UTF_8))
                + "." + encode(claims.getBytes(StandardCharsets.UTF_8));
        return content + "." + encode(signature(content, "SHA256withECDSAinP1363Format"));
    }

    byte[] signature(String content, String algorithm) {
        try {
            Signature signer = Signature.getInstance(algorithm);
            signer.initSign(keys.getPrivate());
            signer.update(content.getBytes(StandardCharsets.US_ASCII));
            return signer.sign();
        } catch (GeneralSecurityException failure) {
            throw new IllegalStateException(failure);
        }
    }

    static String encode(byte[] bytes) {
        return Base64.getUrlEncoder().encodeToString(bytes);
    }
}
