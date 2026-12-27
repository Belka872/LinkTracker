package backend.academy.linktracker.scrapper;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(
        classes = {ScrapperApplication.class, TestcontainersConfiguration.class, PersistenceTestConfiguration.class},
        webEnvironment = SpringBootTest.WebEnvironment.MOCK,
        properties = {"app.persistence.access-type=SQL"})
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = "app.valkey.cache.enabled=false")
class SqlNoValkeyCacheScrapperHttpBlackboxTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private StubLinkClient stubLinkClient;

    @BeforeEach
    void cleanDatabase() {
        TestDatabaseCleaner.truncate(
                jdbcTemplate, "chat_tags, subscription_tags, subscription_filters, subscriptions, tags, links, chats");
        redisTemplate.execute((RedisCallback<Void>) connection -> {
            connection.serverCommands().flushDb();
            return null;
        });
        stubLinkClient.reset();
    }

    @Test
    void shouldNotStoreListLinksResponseInValkeyWhenCacheIsDisabled() throws Exception {
        URI link = URI.create("https://github.com/user/no-cache");
        stubLinkClient.setLastUpdated(link, Instant.parse("2024-01-01T00:00:00Z"));

        assertThat(registerChat(71L)).isEqualTo(200);
        assertThat(addLink(71L, link, List.of("work"))).isEqualTo(200);

        String response = listLinksBody(71L);

        assertThat(response).contains("\"size\":1").contains(link.toString());
        assertThat(redisTemplate.hasKey("71")).isFalse();
    }

    private int registerChat(long chatId) throws Exception {
        return ScrapperHttpTestHelper.registerChat(mockMvc, chatId);
    }

    private int addLink(long chatId, URI link, List<String> tags) throws Exception {
        return ScrapperHttpTestHelper.addLink(mockMvc, chatId, link, tags);
    }

    private String listLinksBody(long chatId) throws Exception {
        return ScrapperHttpTestHelper.listLinksBody(mockMvc, chatId);
    }
}
