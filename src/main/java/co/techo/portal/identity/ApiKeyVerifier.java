package co.techo.portal.identity;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

public final class ApiKeyVerifier {

    private final byte[] expectedDigest;

    public ApiKeyVerifier(String expected) {
        this.expectedDigest = digest(expected);
    }

    public boolean matches(String candidate) {
        return candidate != null && MessageDigest.isEqual(expectedDigest, digest(candidate));
    }

    private static byte[] digest(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException unavailable) {
            throw new IllegalStateException(unavailable);
        }
    }
}
