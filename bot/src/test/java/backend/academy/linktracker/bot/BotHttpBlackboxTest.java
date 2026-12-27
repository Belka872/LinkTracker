package backend.academy.linktracker.bot;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.pengrad.telegrambot.TelegramBot;
import com.pengrad.telegrambot.UpdatesListener;
import com.pengrad.telegrambot.request.BaseRequest;
import com.pengrad.telegrambot.request.SendMessage;
import com.pengrad.telegrambot.response.BaseResponse;
import com.pengrad.telegrambot.response.SendResponse;
import com.pengrad.telegrambot.utility.BotUtils;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.MOCK,
        properties = {
            "app.telegram.url=http://localhost:18080/bot",
            "app.telegram.token=test-token",
            "app.scrapper.base-url=http://localhost:18081",
            "app.kafka.link-updates.enabled=false",
            "spring.cloud.discovery.enabled=false",
            "spring.cloud.service-registry.auto-registration.enabled=false"
        })
@AutoConfigureMockMvc
class BotHttpBlackboxTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void shouldReturn200ForValidUpdateRequest() throws Exception {
        mockMvc.perform(post("/updates").contentType(MediaType.APPLICATION_JSON).content("""
                                {
                                  "id": 1,
                                  "url": "https://github.com/octocat/Hello-World",
                                  "description": "updated",
                                  "tgChatIds": [1]
                                }
                                """))
                .andExpect(status().isOk());
    }

    @Test
    void shouldReturn400ForInvalidUpdateRequest() throws Exception {
        mockMvc.perform(post("/updates").contentType(MediaType.APPLICATION_JSON).content("{\"id\":0}"))
                .andExpect(status().isBadRequest());
    }

    @TestConfiguration
    static class TelegramStubConfiguration {

        @Bean
        @Primary
        TelegramBot stubTelegramBot() {
            return new StubTelegramBot();
        }
    }

    private static final class StubTelegramBot extends TelegramBot {

        private StubTelegramBot() {
            super("test-token");
        }

        @Override
        public <T extends BaseRequest<T, R>, R extends BaseResponse> R execute(BaseRequest<T, R> request) {
            if (request instanceof SendMessage) {
                SendResponse response =
                        BotUtils.fromJson("{\"ok\":true,\"result\":{\"message_id\":1}}", SendResponse.class);
                return (R) response;
            }
            return null;
        }

        @Override
        public void setUpdatesListener(UpdatesListener listener) {}
    }
}
