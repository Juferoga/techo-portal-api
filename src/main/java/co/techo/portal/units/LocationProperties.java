package co.techo.portal.units;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("techo.locations")
public record LocationProperties(Duration lifetime, Duration budget) {
}
