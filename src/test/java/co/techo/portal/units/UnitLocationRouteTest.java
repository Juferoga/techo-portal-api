package co.techo.portal.units;

import static co.techo.portal.support.Fixtures.OWNER;
import static co.techo.portal.support.Fixtures.REQUEST_ID;
import static co.techo.portal.support.Fixtures.TECHNICIAN;
import static co.techo.portal.support.Fixtures.TENANT;
import static co.techo.portal.support.Fixtures.json;
import static co.techo.portal.support.Fixtures.maintenanceRequest;
import static co.techo.portal.support.Fixtures.object;
import static co.techo.portal.support.Fixtures.page;
import static co.techo.portal.support.Fixtures.requestDetail;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import co.techo.portal.support.FakeService.Reply;
import co.techo.portal.support.PortalCall;
import co.techo.portal.support.PortalIntegrationTest;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = {"techo.locations.lifetime=1m", "techo.locations.budget=300ms"})
class UnitLocationRouteTest extends PortalIntegrationTest {

    private final String unit = UUID.randomUUID().toString();
    private final String building = UUID.randomUUID().toString();

    @Test
    void locatesEveryRequestAskingOnceForEachUnitAndBuilding() {
        String neighbour = UUID.randomUUID().toString();
        publish(unit, "A-101");
        publish(neighbour, "A-102");
        publishBuilding();
        assignments(unit, unit, neighbour);

        JsonNode first = get("/maintenance-requests").asTechnician().send().body().path("items");
        get("/maintenance-requests").asTechnician().send();

        assertLocation(first.get(0), "A-101", "Calle Ficticia 1");
        assertLocation(first.get(2), "A-102", "Calle Ficticia 1");
        assertEquals(
                List.of("GET /units/" + unit, "GET /buildings/" + building, "GET /units/" + neighbour),
                CONTRACTS.calls());
        assertEquals(TECHNICIAN, CONTRACTS.received().getFirst().header("Remote-User"));
    }

    @Test
    void locatesTheDetailTheHomeAndTheAnswerOfAnAction() {
        publish(unit, "A-101");
        publishBuilding();
        assignments(unit);
        MAINTENANCE.on("GET /requests/" + REQUEST_ID, Reply.ok(json(detail())));
        MAINTENANCE.on("POST /requests/" + REQUEST_ID + "/start", Reply.ok(json(detail())));

        JsonNode home = get("/home").asTechnician().send().body().path("openRequests").get(0);
        JsonNode read = get("/maintenance-requests/" + REQUEST_ID).asTechnician().send().body();
        JsonNode started = post("/maintenance-requests/" + REQUEST_ID + "/start").asTechnician().send().body();

        Stream.of(home, read, started).forEach(request -> assertLocation(request, "A-101", "Calle Ficticia 1"));
    }

    @Test
    void anUnavailableContractsLeavesTheListWithoutLocationsAfterOneAttempt() {
        CONTRACTS.on("GET /units/" + unit, Reply.status(503));
        Map<String, Object> claimed = maintenanceRequest(
                UUID.randomUUID().toString(), TENANT, OWNER, TECHNICIAN, "2026-12-03");
        claimed.put("unitId", unit);
        claimed.put("unitCode", "inventado");
        claimed.put("buildingAddress", "inventada");
        MAINTENANCE.answer("GET /requests", request -> Reply.ok(json(
                page(claimed, assigned(UUID.randomUUID().toString(), "2026-12-02")))));

        PortalCall.Answer answer = get("/maintenance-requests").asTechnician().send();

        assertEquals(200, answer.status());
        assertEquals(2, answer.body().path("items").size());
        answer.body().path("items").forEach(item -> assertTrue(item.path("unitCode").isMissingNode()
                && item.path("buildingName").isMissingNode()
                && item.path("buildingAddress").isMissingNode(), item::toString));
        assertEquals(List.of("GET /units/" + unit), CONTRACTS.calls());
    }

    @ParameterizedTest
    @ValueSource(ints = {404, 500})
    void aFailingBuildingKeepsWhatTheUnitsSayAndIsAskedOnce(int status) {
        String neighbour = UUID.randomUUID().toString();
        publish(unit, "A-101");
        publish(neighbour, "A-102");
        CONTRACTS.on("GET /buildings/" + building, Reply.status(status));
        assignments(unit, neighbour);

        JsonNode item = get("/maintenance-requests").asTechnician().send().body().path("items").get(0);

        assertEquals("A-101", item.path("unitCode").asText());
        assertEquals("Edificio de prueba", item.path("buildingName").asText());
        assertTrue(item.path("buildingAddress").isMissingNode());
        assertEquals(1, CONTRACTS.calls().stream().filter(call -> call.contains("/buildings/")).count());
    }

    @Test
    void aSlowContractsCannotHoldTheListBeyondTheBudget() {
        String[] units = Stream.generate(() -> UUID.randomUUID().toString()).limit(12).toArray(String[]::new);
        Stream.of(units).forEach(slow -> CONTRACTS.on("GET /units/" + slow,
                Reply.ok(json(object("code", "L-1"))).after(Duration.ofMillis(120))));
        assignments(units);

        PortalCall.Answer answer = get("/maintenance-requests").asTechnician().send();

        assertEquals(200, answer.status());
        assertEquals(12, answer.body().path("items").size());
        assertTrue(CONTRACTS.received().size() < 6, CONTRACTS.calls()::toString);
    }

    private Map<String, Object> detail() {
        Map<String, Object> detail = requestDetail(TENANT, OWNER, TECHNICIAN);
        detail.put("unitId", unit);
        return detail;
    }

    private void publish(String unitId, String code) {
        CONTRACTS.on("GET /units/" + unitId, Reply.ok(json(object(
                "id", unitId, "buildingId", building, "buildingName", "Edificio de prueba", "code", code,
                "photos", List.of()))));
    }

    private void publishBuilding() {
        CONTRACTS.on("GET /buildings/" + building,
                Reply.ok(json(object("id", building, "address", "Calle Ficticia 1"))));
    }

    private static Map<String, Object> assigned(String unitId, String createdAt) {
        Map<String, Object> request = maintenanceRequest(
                UUID.randomUUID().toString(), TENANT, OWNER, TECHNICIAN, createdAt);
        request.put("unitId", unitId);
        return request;
    }

    private static void assignments(String... unitIds) {
        Object[] requests = new Object[unitIds.length];
        for (int index = 0; index < unitIds.length; index++) {
            requests[index] = assigned(unitIds[index], "2026-11-" + (28 - index));
        }
        MAINTENANCE.answer("GET /requests", request -> Reply.ok(json(
                "ASSIGNED".equals(request.query().getOrDefault("status", "ASSIGNED")) ? page(requests) : page())));
    }

    private static void assertLocation(JsonNode request, String code, String address) {
        assertEquals(code, request.path("unitCode").asText(), request::toString);
        assertEquals("Edificio de prueba", request.path("buildingName").asText());
        assertEquals(address, request.path("buildingAddress").asText());
    }
}
