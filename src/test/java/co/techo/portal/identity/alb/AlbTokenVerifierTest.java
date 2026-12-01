package co.techo.portal.identity.alb;

import static co.techo.portal.support.Fixtures.json;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.techo.commons.error.UnauthenticatedException;
import co.techo.commons.identity.UserIdentity;
import co.techo.portal.identity.HeaderSource;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.interfaces.ECPublicKey;
import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.stream.Stream;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class AlbTokenVerifierTest {

    private static final TestAlb ALB = TestAlb.create();

    private final List<String> requestedKeys = new ArrayList<>();
    private final AlbOidcIdentityResolver resolver = new AlbOidcIdentityResolver(new AlbTokenVerifier(
            this::trustedKey, TestAlb.ARN, TestAlb.ISSUER, TestAlb.CLIENT, new ObjectMapper(), Clock.systemUTC()));

    @Test
    void takesTheUserFromThePreferredUsernameOfAPaddedToken() {
        String token = ALB.token();

        UserIdentity identity = resolve(token);

        assertTrue(token.contains("="), "the fixture must carry base64 padding");
        assertEquals(new UserIdentity("inquilino.demo", "inquilino.demo@techo.test", "Inés Muñoz Demo",
                Set.of("inquilinos")), identity);
        assertEquals(List.of(TestAlb.KEY_ID), requestedKeys);
    }

    @Test
    void worksWithoutTheOptionalClaims() {
        UserIdentity identity = resolve(ALB.sign(TestAlb.header(), Map.of("preferred_username", "sin.datos")));

        assertEquals(new UserIdentity("sin.datos", "", "", Set.of()), identity);
    }

    static Stream<Tampering> headerTampering() {
        return Stream.of(
                new Tampering("alg none", header -> header.put("alg", "none")),
                new Tampering("alg HS256", header -> header.put("alg", "HS256")),
                new Tampering("alg ES384", header -> header.put("alg", "ES384")),
                new Tampering("other signer", header -> header.put("signer", TestAlb.ARN + "0")),
                new Tampering("no signer", header -> header.remove("signer")),
                new Tampering("other issuer", header -> header.put("iss", "https://otro.techo.test")),
                new Tampering("no issuer", header -> header.remove("iss")),
                new Tampering("admin client", header -> header.put("client", "alb-admin")),
                new Tampering("no client", header -> header.remove("client")),
                new Tampering("expired", header -> header.put("exp", Instant.now().getEpochSecond() - 1)),
                new Tampering("no expiration", header -> header.remove("exp")),
                new Tampering("textual expiration", header -> header.put("exp", "9999999999")),
                new Tampering("no key id", header -> header.remove("kid")),
                new Tampering("key id with path", header -> header.put("kid", "../../latest/meta-data")),
                new Tampering("key id with url", header -> header.put("kid", "@ajeno.test/llave")));
    }

    @ParameterizedTest
    @MethodSource("headerTampering")
    void rejectsWronglyAddressedTokensBeforeFetchingAnyKey(Tampering tampering) {
        Map<String, Object> header = TestAlb.header();
        tampering.change().accept(header);
        String token = ALB.sign(header, TestAlb.claims());

        assertThrows(UnauthenticatedException.class, () -> resolve(token));
        assertTrue(requestedKeys.isEmpty(), requestedKeys::toString);
    }

    @Test
    void theExpirationInThePayloadDoesNotCount() {
        Map<String, Object> header = TestAlb.header();
        header.remove("exp");
        Map<String, Object> claims = TestAlb.claims();
        claims.put("exp", Instant.now().getEpochSecond() + 600);

        assertThrows(UnauthenticatedException.class, () -> resolve(ALB.sign(header, claims)));
    }

    @Test
    void rejectsASignatureFromAnotherKey() {
        assertThrows(UnauthenticatedException.class, () -> resolve(TestAlb.create().token()));
    }

    @Test
    void rejectsATamperedPayloadOrHeader() {
        String[] parts = ALB.token().split("\\.");
        Map<String, Object> claims = TestAlb.claims();
        claims.put("preferred_username", "propietario.demo");
        Map<String, Object> header = TestAlb.header();
        header.put("exp", Instant.now().getEpochSecond() + 9000);

        assertThrows(UnauthenticatedException.class,
                () -> resolve(parts[0] + "." + part(json(claims)) + "." + parts[2]));
        assertThrows(UnauthenticatedException.class,
                () -> resolve(part(json(header)) + "." + parts[1] + "." + parts[2]));
    }

    @Test
    void theSignatureCoversThePaddingExactlyAsReceived() {
        String[] parts = ALB.token().split("\\.");
        String stripped = parts[0].replace("=", "") + "." + parts[1].replace("=", "") + "." + parts[2];

        assertThrows(UnauthenticatedException.class, () -> resolve(stripped));
    }

    @Test
    void rejectsOtherSignatureShapes() throws Exception {
        String[] parts = ALB.token().split("\\.");
        String content = parts[0] + "." + parts[1];
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(ALB.pem().getBytes(StandardCharsets.US_ASCII), "HmacSHA256"));
        List<byte[]> forged = List.of(
                ALB.signature(content, "SHA256withECDSA"),
                new byte[64],
                mac.doFinal(content.getBytes(StandardCharsets.US_ASCII)),
                Arrays.copyOf(ALB.signature(content, "SHA256withECDSAinP1363Format"), 63),
                new byte[0]);

        forged.forEach(signature -> assertThrows(UnauthenticatedException.class,
                () -> resolve(content + "." + TestAlb.encode(signature))));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "abc", "a.b", "a.b.c.d", "!!!.e30=.e30=", "W10=.e30=.e30=", "bm8=.e30=.e30="})
    void rejectsMalformedTokens(String token) {
        assertThrows(UnauthenticatedException.class, () -> resolve(token));
    }

    @Test
    void rejectsOversizedAndDuplicatedContent() {
        String duplicated = json(TestAlb.header()).replaceFirst("\\{", "{\"client\":\"alb-admin\",");

        assertThrows(UnauthenticatedException.class, () -> resolve("a".repeat(20_000)));
        assertThrows(UnauthenticatedException.class,
                () -> resolve(ALB.signText(duplicated, json(TestAlb.claims()))));
        assertThrows(UnauthenticatedException.class,
                () -> resolve(ALB.signText(json(TestAlb.header()), "[]")));
    }

    static Stream<Tampering> claimTampering() {
        return Stream.of(
                new Tampering("only sub", claims -> claims.remove("preferred_username")),
                new Tampering("numeric user", claims -> claims.put("preferred_username", 7)),
                new Tampering("user with comma", claims -> claims.put("preferred_username", "a,b")),
                new Tampering("group smuggling", claims -> claims.put("groups", List.of("inquilinos,admins"))),
                new Tampering("textual groups", claims -> claims.put("groups", "inquilinos")),
                new Tampering("numeric group", claims -> claims.put("groups", List.of(1))),
                new Tampering("name with line break", claims -> claims.put("name", "a\r\nRemote-User: x")),
                new Tampering("numeric email", claims -> claims.put("email", 1)));
    }

    @ParameterizedTest
    @MethodSource("claimTampering")
    void rejectsSignedClaimsThatCannotBecomeAnIdentity(Tampering tampering) {
        Map<String, Object> claims = TestAlb.claims();
        tampering.change().accept(claims);

        assertThrows(UnauthenticatedException.class, () -> resolve(ALB.sign(TestAlb.header(), claims)));
    }

    @Test
    void demandsExactlyOneTokenHeader() {
        assertThrows(UnauthenticatedException.class, () -> resolver.resolve(name -> List.of()));
        assertThrows(UnauthenticatedException.class,
                () -> resolver.resolve(name -> List.of(ALB.token(), ALB.token())));
    }

    private UserIdentity resolve(String token) {
        HeaderSource headers = name -> name.equals("x-amzn-oidc-data") ? List.of(token) : List.of("falsa");
        return resolver.resolve(headers);
    }

    private ECPublicKey trustedKey(String keyId) {
        requestedKeys.add(keyId);
        return ALB.publicKey();
    }

    private static String part(String text) {
        return TestAlb.encode(text.getBytes(StandardCharsets.UTF_8));
    }

    record Tampering(String name, Consumer<Map<String, Object>> change) {

        @Override
        public String toString() {
            return name;
        }
    }
}
