package co.techo.portal.identity;

import co.techo.portal.config.Settings;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("techo.bot")
public record BotApiProperties(String apiKey) {

    public BotApiProperties {
        apiKey = Settings.required(apiKey, "API_KEY_BOT");
    }

    @Override
    public String toString() {
        return "BotApiProperties[apiKey=hidden]";
    }
}
