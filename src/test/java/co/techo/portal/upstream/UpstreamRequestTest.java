package co.techo.portal.upstream;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class UpstreamRequestTest {

    @Test
    void onlyReadsAndKeyedPostsAreRetryable() {
        assertTrue(UpstreamRequest.get("leases").retryable());
        assertTrue(UpstreamRequest.idempotentPost("llave", "{}", "payments").retryable());
        assertFalse(UpstreamRequest.post("{}", "requests").retryable());
        assertFalse(UpstreamRequest.delete("requests").retryable());
        assertFalse(UpstreamRequest.get("units").withoutRetry().retryable());
    }

    @ParameterizedTest
    @ValueSource(strings = {"POST", "DELETE", "PUT"})
    void cannotMarkAnUnsafeRequestAsRetryable(String method) {
        assertThrows(IllegalArgumentException.class,
                () -> new UpstreamRequest(method, List.of("requests"), Map.of(), null, Map.of(), true));
    }
}
