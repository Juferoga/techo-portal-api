package co.techo.portal.identity.alb;

import co.techo.commons.error.UnauthenticatedException;
import com.fasterxml.jackson.core.StreamReadFeature;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.ObjectReader;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.Signature;
import java.security.interfaces.ECPublicKey;
import java.time.Clock;
import java.util.Base64;
import java.util.regex.Pattern;

public class AlbTokenVerifier {

    private static final String ALGORITHM = "ES256";
    private static final String JCA_ALGORITHM = "SHA256withECDSAinP1363Format";
    private static final int SIGNATURE_BYTES = 64;
    private static final int MAX_TOKEN_LENGTH = 16_384;
    private static final Pattern KEY_ID = Pattern.compile(
            "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}");

    private final AlbPublicKeySource publicKeys;
    private final String signer;
    private final String issuer;
    private final String client;
    private final ObjectReader json;
    private final Clock clock;

    public AlbTokenVerifier(
            AlbPublicKeySource publicKeys,
            String signer,
            String issuer,
            String client,
            ObjectMapper mapper,
            Clock clock) {
        this.publicKeys = publicKeys;
        this.signer = signer;
        this.issuer = issuer;
        this.client = client;
        this.json = mapper.reader()
                .with(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
                .with(DeserializationFeature.FAIL_ON_TRAILING_TOKENS);
        this.clock = clock;
    }

    public JsonNode verifiedClaims(String token) {
        if (token == null || token.length() > MAX_TOKEN_LENGTH) {
            throw rejected();
        }
        String[] parts = token.split("\\.", -1);
        if (parts.length != 3) {
            throw rejected();
        }
        JsonNode header = decodeObject(parts[0]);
        String keyId = text(header, "kid");
        if (!ALGORITHM.equals(text(header, "alg"))
                || keyId == null
                || !KEY_ID.matcher(keyId).matches()
                || !signer.equals(text(header, "signer"))
                || !issuer.equals(text(header, "iss"))
                || !client.equals(text(header, "client"))
                || !isUnexpired(header.get("exp"))) {
            throw rejected();
        }
        verifySignature(publicKeys.publicKey(keyId), parts[0] + "." + parts[1], decode(parts[2]));
        return decodeObject(parts[1]);
    }

    private boolean isUnexpired(JsonNode expiration) {
        return expiration != null
                && expiration.isNumber()
                && expiration.asDouble() > clock.instant().getEpochSecond();
    }

    private static void verifySignature(ECPublicKey key, String signedContent, byte[] signature) {
        if (signature.length != SIGNATURE_BYTES) {
            throw rejected();
        }
        try {
            Signature verifier = Signature.getInstance(JCA_ALGORITHM);
            verifier.initVerify(key);
            verifier.update(signedContent.getBytes(StandardCharsets.US_ASCII));
            if (!verifier.verify(signature)) {
                throw rejected();
            }
        } catch (GeneralSecurityException invalid) {
            throw rejected();
        }
    }

    private JsonNode decodeObject(String part) {
        try {
            JsonNode node = json.readTree(decode(part));
            if (node == null || !node.isObject()) {
                throw rejected();
            }
            return node;
        } catch (IOException malformed) {
            throw rejected();
        }
    }

    private static byte[] decode(String part) {
        try {
            return Base64.getUrlDecoder().decode(part);
        } catch (IllegalArgumentException malformed) {
            throw rejected();
        }
    }

    private static String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value != null && value.isTextual() ? value.textValue() : null;
    }

    static UnauthenticatedException rejected() {
        return new UnauthenticatedException("No pudimos validar tu sesión.");
    }
}
