package co.techo.portal.units;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class ExpiringCacheTest {

    private Instant now = Instant.parse("2026-12-01T10:00:00Z");

    private final Clock clock = new Clock() {
        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    };

    private final ExpiringCache<String> cache = new ExpiringCache<>(Duration.ofSeconds(60), 2, clock);

    @Test
    void forgetsEntriesWhenTheyExpire() {
        cache.put("a", "uno");
        now = now.plusSeconds(59);
        assertEquals(Optional.of("uno"), cache.get("a"));

        now = now.plusSeconds(1);

        assertEquals(Optional.empty(), cache.get("a"));
    }

    @Test
    void dropsTheLeastRecentlyUsedEntryBeyondItsCapacity() {
        cache.put("a", "uno");
        cache.put("b", "dos");
        cache.get("a");

        cache.put("c", "tres");

        assertEquals(Optional.empty(), cache.get("b"));
        assertEquals(Optional.of("uno"), cache.get("a"));
    }
}
