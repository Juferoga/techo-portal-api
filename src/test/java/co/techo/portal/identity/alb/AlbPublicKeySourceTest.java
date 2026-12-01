package co.techo.portal.identity.alb;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import co.techo.commons.error.UnauthenticatedException;
import co.techo.portal.support.FakeService;
import co.techo.portal.support.FakeService.Reply;
import co.techo.portal.upstream.HttpTransport;
import co.techo.portal.upstream.UpstreamUnavailableException;
import java.io.IOException;
import java.net.URI;
import java.security.interfaces.ECPublicKey;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AlbPublicKeySourceTest {

    private static final FakeService ENDPOINT = FakeService.start();
    private static final HttpTransport TRANSPORT = new HttpTransport(Duration.ofSeconds(1), Duration.ofSeconds(1));
    private static final String ROUTE = "GET /" + TestAlb.KEY_ID;

    private final AlbPublicKeySource source = new HttpAlbPublicKeySource(URI.create(ENDPOINT.url()), TRANSPORT);

    @AfterAll
    static void close() throws IOException {
        TRANSPORT.close();
    }

    @BeforeEach
    void reset() {
        ENDPOINT.reset();
    }

    @Test
    void readsThePemPublishedUnderTheKeyId() {
        TestAlb alb = TestAlb.create();
        ENDPOINT.on(ROUTE, Reply.ok(alb.pem()));

        assertEquals(alb.publicKey(), source.publicKey(TestAlb.KEY_ID));
        assertEquals(List.of(ROUTE), ENDPOINT.calls());
    }

    @Test
    void rejectsKeysThatAreMissingOrNotP256() {
        assertThrows(UnauthenticatedException.class, () -> source.publicKey(TestAlb.KEY_ID));
        ENDPOINT.on(ROUTE, Reply.ok("no es una llave"));
        assertThrows(UnauthenticatedException.class, () -> source.publicKey(TestAlb.KEY_ID));
        ENDPOINT.on(ROUTE, Reply.ok(TestAlb.pem(TestAlb.keyPair("secp384r1"))));
        assertThrows(UnauthenticatedException.class, () -> source.publicKey(TestAlb.KEY_ID));
    }

    @ParameterizedTest
    @CsvSource({"500", "429"})
    void anUnavailableEndpointIsNotAnInvalidSession(int status) {
        ENDPOINT.on(ROUTE, Reply.status(status));

        assertThrows(UpstreamUnavailableException.class, () -> source.publicKey(TestAlb.KEY_ID));
    }

    @Test
    void anUnreachableEndpointIsUnavailable() {
        AlbPublicKeySource unreachable =
                new HttpAlbPublicKeySource(URI.create("http://127.0.0.1:1"), TRANSPORT);

        assertThrows(UpstreamUnavailableException.class, () -> unreachable.publicKey(TestAlb.KEY_ID));
    }

    @Test
    void cachesKeysWithABoundAndNeverCachesFailures() {
        ECPublicKey key = TestAlb.create().publicKey();
        AtomicInteger fetches = new AtomicInteger();
        AlbPublicKeySource cache = new CachingAlbPublicKeySource(id -> {
            if (fetches.incrementAndGet() == 1) {
                throw new UpstreamUnavailableException("sin red");
            }
            return key;
        });

        assertThrows(UpstreamUnavailableException.class, () -> cache.publicKey("a"));
        assertSame(key, cache.publicKey("a"));
        assertSame(key, cache.publicKey("a"));
        assertEquals(2, fetches.get());
        for (int index = 0; index < 20; index++) {
            cache.publicKey(UUID.randomUUID().toString());
        }
        cache.publicKey("a");
        assertEquals(23, fetches.get());
    }

    @Test
    void derivesTheEndpointFromTheRegionOfTheArn() {
        assertEquals(URI.create("https://public-keys.auth.elb.us-east-1.amazonaws.com"),
                AlbArn.parse(TestAlb.ARN).publicKeyEndpoint());
        assertThrows(IllegalStateException.class,
                () -> AlbArn.parse(TestAlb.ARN.replace("us-east-1", "us-gov-west-1")));
        assertThrows(IllegalStateException.class,
                () -> AlbArn.parse(TestAlb.ARN.replace("us-east-1", "ajeno.test/x")));
    }
}
