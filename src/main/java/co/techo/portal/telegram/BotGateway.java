package co.techo.portal.telegram;

import co.techo.portal.access.Caller;
import co.techo.portal.upstream.UpstreamClient;
import co.techo.portal.upstream.UpstreamClients;
import co.techo.portal.upstream.UpstreamRequest;
import co.techo.portal.upstream.UpstreamService;
import java.util.Map;
import org.springframework.stereotype.Component;

@Component
public class BotGateway {

    private final UpstreamClient bot;

    public BotGateway(UpstreamClients clients) {
        this.bot = clients.of(UpstreamService.BOT);
    }

    LinkCode linkCode(Caller caller) {
        return bot.fetch(
                caller, UpstreamRequest.post(Map.of("userId", caller.userId()), "link-codes"), LinkCode.class);
    }
}
