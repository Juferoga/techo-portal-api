package co.techo.portal.telegram;

import co.techo.portal.access.Caller;
import co.techo.portal.access.Party;
import co.techo.portal.access.PortalAccess;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TelegramLinkController {

    private final BotGateway bot;

    public TelegramLinkController(BotGateway bot) {
        this.bot = bot;
    }

    @PostMapping("/telegram-links")
    @ResponseStatus(HttpStatus.CREATED)
    @PortalAccess({Party.TENANT, Party.OWNER, Party.TECHNICIAN})
    LinkCode create(Caller caller) {
        return bot.linkCode(caller);
    }
}
