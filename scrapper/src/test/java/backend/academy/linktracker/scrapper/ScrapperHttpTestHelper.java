package backend.academy.linktracker.scrapper;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import java.net.URI;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

final class ScrapperHttpTestHelper {
    private ScrapperHttpTestHelper() {}

    static int registerChat(MockMvc mockMvc, long chatId) throws Exception {
        return mockMvc.perform(post("/tg-chat/{id}", chatId))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    static int deleteChat(MockMvc mockMvc, long chatId) throws Exception {
        return mockMvc.perform(delete("/tg-chat/{id}", chatId))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    static int addLink(MockMvc mockMvc, long chatId, URI link, List<String> tags) throws Exception {
        String tagsJson = tags.stream().map("\"%s\""::formatted).collect(Collectors.joining(","));
        String body = """
                {
                  "link": "%s",
                  "tags": [%s],
                  "filters": ["type=repo"]
                }
                """.formatted(link, tagsJson);
        return mockMvc.perform(post("/links")
                        .header("Tg-Chat-Id", String.valueOf(chatId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    static int deleteLink(MockMvc mockMvc, long chatId, URI link) throws Exception {
        String body = """
                {
                  "link": "%s"
                }
                """.formatted(link);
        return mockMvc.perform(delete("/links")
                        .header("Tg-Chat-Id", String.valueOf(chatId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andReturn()
                .getResponse()
                .getStatus();
    }

    static String listLinksBody(MockMvc mockMvc, long chatId) throws Exception {
        return listLinksBody(mockMvc, chatId, null);
    }

    static String listLinksBody(MockMvc mockMvc, long chatId, String tag) throws Exception {
        MvcResult result;
        if (tag == null) {
            result = mockMvc.perform(get("/links").header("Tg-Chat-Id", String.valueOf(chatId)))
                    .andReturn();
        } else {
            result = mockMvc.perform(get("/links")
                            .header("Tg-Chat-Id", String.valueOf(chatId))
                            .param("tag", tag))
                    .andReturn();
        }
        return result.getResponse().getContentAsString();
    }
}
