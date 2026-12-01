package co.techo.portal.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.techo.portal.access.BotAccess;
import co.techo.portal.access.PortalAccess;
import co.techo.portal.access.PublicAccess;
import co.techo.portal.support.PortalIntegrationTest;
import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import org.yaml.snakeyaml.Yaml;

class ApiContractTest extends PortalIntegrationTest {

    private static final Path SPECIFICATION = Path.of("openapi", "openapi.yaml");
    private static final Set<String> METHODS = Set.of("get", "post", "put", "delete", "patch");

    @Autowired
    @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping mappings;

    @Test
    void everyHandlerDeclaresHowItIsAuthorized() {
        mappings.getHandlerMethods().values().forEach(handler -> {
            boolean open = handler.getBeanType().isAnnotationPresent(PublicAccess.class);
            boolean bot = handler.getBeanType().isAnnotationPresent(BotAccess.class);
            boolean portal = handler.getMethodAnnotation(PortalAccess.class) != null;
            assertEquals(1, List.of(open, bot, portal).stream().filter(flag -> flag).count(), handler::toString);
        });
    }

    @Test
    void onlyBotHandlersLiveUnderTheBotPrefix() {
        mappings.getHandlerMethods().forEach((mapping, handler) -> mapping.getPatternValues().forEach(pattern ->
                assertEquals(pattern.startsWith("/bot/"),
                        handler.getBeanType().isAnnotationPresent(BotAccess.class), pattern)));
    }

    @Test
    void theSpecificationListsExactlyTheImplementedOperations() throws IOException {
        Set<String> implemented = new TreeSet<>();
        mappings.getHandlerMethods().forEach((mapping, handler) -> {
            if (isApi(handler)) {
                mapping.getMethodsCondition().getMethods().forEach(method -> mapping.getPatternValues()
                        .forEach(pattern -> implemented.add(method.name() + " " + pattern)));
            }
        });
        implemented.add("GET /metrics");

        Set<String> documented = new TreeSet<>();
        paths(specification()).forEach((path, operations) -> ((Map<?, ?>) operations).keySet().stream()
                .filter(METHODS::contains)
                .forEach(method -> documented.add(method.toString().toUpperCase(Locale.ROOT) + " " + path)));

        assertEquals(implemented, documented);
    }

    @Test
    void everyReferenceOfTheSpecificationResolves() throws IOException {
        Map<?, ?> specification = specification();
        Matcher references = Pattern.compile("\\$ref: \"#/([^\"]+)\"").matcher(Files.readString(SPECIFICATION));

        assertEquals("3.0.3", specification.get("openapi"));
        while (references.find()) {
            Object node = specification;
            for (String step : references.group(1).split("/")) {
                node = ((Map<?, ?>) node).get(step);
                assertTrue(node != null, references.group(1));
            }
        }
    }

    private static boolean isApi(HandlerMethod handler) {
        return !handler.getBeanType().equals(ApiErrorController.class);
    }

    private static Map<?, ?> specification() throws IOException {
        try (Reader reader = Files.newBufferedReader(SPECIFICATION)) {
            return new Yaml().load(reader);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> paths(Map<?, ?> specification) {
        return (Map<String, Object>) specification.get("paths");
    }
}
