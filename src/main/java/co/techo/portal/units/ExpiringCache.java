package co.techo.portal.units;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

final class ExpiringCache<V> {

    private final Duration lifetime;
    private final Clock clock;
    private final Map<String, Entry<V>> entries;

    ExpiringCache(Duration lifetime, int capacity, Clock clock) {
        this.lifetime = lifetime;
        this.clock = clock;
        this.entries = new LinkedHashMap<>(16, 0.75f, true) {
            private static final long serialVersionUID = 1L;

            @Override
            protected boolean removeEldestEntry(Map.Entry<String, Entry<V>> eldest) {
                return size() > capacity;
            }
        };
    }

    synchronized Optional<V> get(String key) {
        Entry<V> entry = entries.get(key);
        if (entry == null) {
            return Optional.empty();
        }
        if (!clock.instant().isBefore(entry.expiresAt())) {
            entries.remove(key);
            return Optional.empty();
        }
        return Optional.of(entry.value());
    }

    synchronized void put(String key, V value) {
        entries.put(key, new Entry<>(value, clock.instant().plus(lifetime)));
    }

    private record Entry<V>(V value, Instant expiresAt) {
    }
}
