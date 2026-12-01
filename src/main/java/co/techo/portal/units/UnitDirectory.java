package co.techo.portal.units;

import co.techo.commons.error.DomainException;
import co.techo.portal.access.Caller;
import co.techo.portal.upstream.UpstreamException;
import co.techo.portal.upstream.UpstreamUnavailableException;
import co.techo.portal.web.ResourceIds;
import java.time.Clock;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

@Component
public class UnitDirectory {

    private static final Logger LOG = LoggerFactory.getLogger(UnitDirectory.class);
    private static final int CAPACITY = 500;

    private final UnitsGateway contracts;
    private final LocationProperties properties;
    private final Clock clock;
    private final ExpiringCache<UnitSummary> units;
    private final ExpiringCache<BuildingSummary> buildings;

    public UnitDirectory(UnitsGateway contracts, LocationProperties properties, Clock clock) {
        this.contracts = contracts;
        this.properties = properties;
        this.clock = clock;
        this.units = new ExpiringCache<>(properties.lifetime(), CAPACITY, clock);
        this.buildings = new ExpiringCache<>(properties.lifetime(), CAPACITY, clock);
    }

    public Map<String, UnitLocation> locate(Caller caller, Collection<String> unitIds) {
        Lookup lookup = new Lookup(clock.instant().plus(properties.budget()));
        Map<String, UnitLocation> locations = new HashMap<>();
        unitIds.stream()
                .filter(ResourceIds::isValid)
                .distinct()
                .forEach(unitId -> locations.put(unitId, locate(caller, unitId, lookup)));
        return locations;
    }

    private UnitLocation locate(Caller caller, String unitId, Lookup lookup) {
        Optional<UnitSummary> unit = lookup.find(units, unitId, () -> contracts.unit(caller, unitId));
        if (unit.isEmpty()) {
            return UnitLocation.UNKNOWN;
        }
        String address = Optional.ofNullable(unit.get().buildingId())
                .filter(ResourceIds::isValid)
                .flatMap(buildingId -> lookup.building(caller, buildingId))
                .map(BuildingSummary::address)
                .orElse(null);
        return new UnitLocation(unit.get().code(), unit.get().buildingName(), address);
    }

    private final class Lookup {

        private final Instant deadline;
        private final Map<String, Optional<BuildingSummary>> askedBuildings = new HashMap<>();
        private boolean unavailable;

        private Lookup(Instant deadline) {
            this.deadline = deadline;
        }

        private Optional<BuildingSummary> building(Caller caller, String buildingId) {
            return askedBuildings.computeIfAbsent(
                    buildingId, id -> find(buildings, id, () -> contracts.building(caller, id)));
        }

        private <V> Optional<V> find(ExpiringCache<V> cache, String id, Supplier<V> loader) {
            Optional<V> cached = cache.get(id);
            if (cached.isPresent() || unavailable || !clock.instant().isBefore(deadline)) {
                return cached;
            }
            try {
                V value = loader.get();
                cache.put(id, value);
                return Optional.of(value);
            } catch (UpstreamUnavailableException down) {
                unavailable = true;
                LOG.warn("unit locations skipped: {}", down.getMessage());
                return Optional.empty();
            } catch (UpstreamException | DomainException failure) {
                LOG.warn("unit location not available: {}", failure.getMessage());
                return Optional.empty();
            }
        }
    }
}
