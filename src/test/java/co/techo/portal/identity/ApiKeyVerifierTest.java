package co.techo.portal.identity;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class ApiKeyVerifierTest {

    private final ApiKeyVerifier verifier = new ApiKeyVerifier("llave-correcta");

    @Test
    void acceptsOnlyTheExactKey() {
        assertTrue(verifier.matches("llave-correcta"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"llave-correct", "llave-correcta ", "LLAVE-CORRECTA", "otra"})
    void rejectsAnythingElse(String candidate) {
        assertFalse(verifier.matches(candidate));
    }
}
