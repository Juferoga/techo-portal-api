package co.techo.portal.telegram;

import static co.techo.portal.support.Fixtures.OWNER;
import static co.techo.portal.support.Fixtures.STRANGER;
import static co.techo.portal.support.Fixtures.json;
import static co.techo.portal.support.Fixtures.object;
import static org.junit.jupiter.api.Assertions.assertEquals;

import co.techo.portal.support.FakeService.Received;
import co.techo.portal.support.FakeService.Reply;
import co.techo.portal.support.PortalCall;
import co.techo.portal.support.PortalIntegrationTest;
import org.junit.jupiter.api.Test;

class TelegramLinkRouteTest extends PortalIntegrationTest {

    @Test
    void asksTheBotForACodeOfTheCallerUsingTheSharedKey() {
        BOT.on("POST /link-codes",
                Reply.of(201, json(object("code", "AB2CD3", "expiresAt", "2026-12-01T10:10:00-05:00"))));

        PortalCall.Answer answer = post("/telegram-links")
                .asOwner()
                .header("X-Api-Key", "la-del-cliente")
                .json(object("userId", STRANGER))
                .send();

        assertEquals(201, answer.status());
        assertEquals("AB2CD3", answer.body().path("code").asText());
        Received sent = BOT.single();
        assertEquals(BOT_KEY, sent.header("X-Api-Key"));
        assertEquals("{\"userId\":\"" + OWNER + "\"}", sent.body());
        assertEquals("web", sent.header("X-Client"));
    }
}
