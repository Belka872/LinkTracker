package backend.academy.linktracker.scrapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import backend.academy.linktracker.scrapper.configuration.ValkeyCacheConfiguration;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@ActiveProfiles("test")
abstract class AbstractScrapperHttpBlackboxTest {
    private static final URI TEST_LINK = URI.create("https://github.com/user/repo");
    private static final AtomicLong CHAT_IDS = new AtomicLong(10_000);

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected StubLinkClient stubLinkClient;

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
    void shouldAddAndGetLink() throws Exception {
        long chatId = nextChatId();
        stubLinkClient.setLastUpdated(TEST_LINK, Instant.parse("2024-01-01T00:00:00Z"));

        assertThat(registerChat(chatId)).isEqualTo(200);
        assertThat(addLink(chatId, TEST_LINK, List.of("work"))).isEqualTo(200);

        String response = listLinksBody(chatId, null);
        assertThat(response).contains("\"size\":1");
        assertThat(response).contains(TEST_LINK.toString());
        assertThat(response).contains("work");
    }

    @Test
    void shouldAddAndDeleteLink() throws Exception {
        long chatId = nextChatId();
        stubLinkClient.setLastUpdated(TEST_LINK, Instant.parse("2024-01-01T00:00:00Z"));

        assertThat(registerChat(chatId)).isEqualTo(200);
        assertThat(addLink(chatId, TEST_LINK, List.of())).isEqualTo(200);
        assertThat(deleteLink(chatId, TEST_LINK)).isEqualTo(200);

        String response = listLinksBody(chatId, null);
        assertThat(response).contains("\"size\":0");
    }

    @Test
    void shouldRejectDeleteForNonExistingChat() throws Exception {
        long chatId = nextChatId();
        long missingChatId = nextChatId();
        stubLinkClient.setLastUpdated(TEST_LINK, Instant.parse("2024-01-01T00:00:00Z"));

        assertThat(registerChat(chatId)).isEqualTo(200);
        assertThat(addLink(chatId, TEST_LINK, List.of())).isEqualTo(200);

        int status = deleteLink(missingChatId, TEST_LINK);
        String response = listLinksBody(chatId, null);

        assertThat(status).isNotEqualTo(200);
        assertThat(response).contains(TEST_LINK.toString());
    }

    @Test
    void shouldRejectAddLinkForNonExistingChat() throws Exception {
        long chatId = nextChatId();
        long missingChatId = nextChatId();
        stubLinkClient.setLastUpdated(TEST_LINK, Instant.parse("2024-01-01T00:00:00Z"));
        assertThat(registerChat(chatId)).isEqualTo(200);

        int status = addLink(missingChatId, TEST_LINK, List.of());

        assertThat(status).isNotEqualTo(200);
    }

    @Test
    void shouldRejectAddLinkForDeletedChat() throws Exception {
        long chatId = nextChatId();
        stubLinkClient.setLastUpdated(TEST_LINK, Instant.parse("2024-01-01T00:00:00Z"));

        assertThat(registerChat(chatId)).isEqualTo(200);
        assertThat(deleteChat(chatId)).isEqualTo(200);

        int status = addLink(chatId, TEST_LINK, List.of());

        assertThat(status).isNotEqualTo(200);
    }

    @Test
    void shouldReturn404ForDeletingNonExistingChat() throws Exception {
        long missingChatId = nextChatId();

        int status = deleteChat(missingChatId);

        assertThat(status).isEqualTo(404);
    }

    @Test
    void shouldNotExposeJavaStackTraceInErrorResponse() throws Exception {
        long missingChatId = nextChatId();

        MvcResult result =
                mockMvc.perform(delete("/tg-chat/{id}", missingChatId)).andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(404);
        assertThat(result.getResponse().getContentAsString())
                .contains("\"stacktrace\":[]")
                .doesNotContain("backend.academy.linktracker.scrapper");
    }

    @Test
    void shouldReturnValidationDetailsWithoutJavaStackTrace() throws Exception {
        long chatId = nextChatId();

        MvcResult result = mockMvc.perform(post("/tags")
                        .header("Tg-Chat-Id", String.valueOf(chatId))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": ""
                                }
                                """))
                .andReturn();

        assertThat(result.getResponse().getStatus()).isEqualTo(400);
        assertThat(result.getResponse().getContentAsString())
                .contains("\"exceptionMessage\":\"name: must not be blank\"")
                .contains("\"stacktrace\":[]")
                .doesNotContain("backend.academy.linktracker.scrapper");
    }

    @Test
    void shouldFilterLinksByTag() throws Exception {
        long chatId = nextChatId();
        URI first = URI.create("https://github.com/user/repo-a");
        URI second = URI.create("https://github.com/user/repo-b");
        stubLinkClient.setLastUpdated(first, Instant.parse("2024-01-01T00:00:00Z"));
        stubLinkClient.setLastUpdated(second, Instant.parse("2024-01-01T00:00:00Z"));

        assertThat(registerChat(chatId)).isEqualTo(200);
        assertThat(addLink(chatId, first, List.of("work"))).isEqualTo(200);
        assertThat(addLink(chatId, second, List.of("docs"))).isEqualTo(200);

        String response = listLinksBody(chatId, "work");
        assertThat(response).contains("\"size\":1");
        assertThat(response).contains(first.toString());
        assertThat(response).doesNotContain(second.toString());
    }

    @Test
    void shouldCacheListLinksResponseInValkeyByChatId() throws Exception {
        long chatId = nextChatId();
        stubLinkClient.setLastUpdated(TEST_LINK, Instant.parse("2024-01-01T00:00:00Z"));

        assertThat(registerChat(chatId)).isEqualTo(200);
        assertThat(addLink(chatId, TEST_LINK, List.of("work"))).isEqualTo(200);

        String response = listLinksBody(chatId, null);

        assertThat(response).contains("\"size\":1");
        String cacheKey = cacheKey(chatId);
        assertThat(redisTemplate.hasKey(cacheKey)).isTrue();
        assertThat(redisTemplate.opsForValue().get(cacheKey))
                .contains("\"size\":1")
                .contains(TEST_LINK.toString())
                .contains("work");
    }

    @Test
    void shouldReturnCachedListLinksResponseWhenDatabaseChangesBehindApi() throws Exception {
        long chatId = nextChatId();
        stubLinkClient.setLastUpdated(TEST_LINK, Instant.parse("2024-01-01T00:00:00Z"));

        assertThat(registerChat(chatId)).isEqualTo(200);
        assertThat(addLink(chatId, TEST_LINK, List.of("work"))).isEqualTo(200);

        String firstResponse = listLinksBody(chatId, null);
        jdbcTemplate.update("delete from subscription_filters");
        jdbcTemplate.update("delete from subscription_tags");
        jdbcTemplate.update("delete from subscriptions");
        jdbcTemplate.update("delete from links");

        String secondResponse = listLinksBody(chatId, null);

        assertThat(firstResponse).contains("\"size\":1");
        assertThat(secondResponse).isEqualTo(firstResponse);
    }

    @Test
    void shouldEvictCachedListLinksResponseAfterAddingLink() throws Exception {
        long chatId = nextChatId();
        URI first = URI.create("https://github.com/user/repo-cache-a");
        URI second = URI.create("https://github.com/user/repo-cache-b");
        stubLinkClient.setLastUpdated(first, Instant.parse("2024-01-01T00:00:00Z"));
        stubLinkClient.setLastUpdated(second, Instant.parse("2024-01-01T00:00:00Z"));

        assertThat(registerChat(chatId)).isEqualTo(200);
        assertThat(addLink(chatId, first, List.of("work"))).isEqualTo(200);
        assertThat(listLinksBody(chatId, null)).contains("\"size\":1");

        assertThat(addLink(chatId, second, List.of("docs"))).isEqualTo(200);

        await().atMost(Duration.ofSeconds(5))
                .untilAsserted(() -> assertThat(listLinksBody(chatId, null)).contains("\"size\":2"));
        String response = listLinksBody(chatId, null);
        assertThat(response).contains(first.toString());
        assertThat(response).contains(second.toString());
    }

    @Test
    void shouldEvictCachedListLinksResponseAfterDeletingLink() throws Exception {
        long chatId = nextChatId();
        stubLinkClient.setLastUpdated(TEST_LINK, Instant.parse("2024-01-01T00:00:00Z"));

        assertThat(registerChat(chatId)).isEqualTo(200);
        assertThat(addLink(chatId, TEST_LINK, List.of("work"))).isEqualTo(200);
        assertThat(listLinksBody(chatId, null)).contains("\"size\":1");

        assertThat(deleteLink(chatId, TEST_LINK)).isEqualTo(200);

        await().atMost(Duration.ofSeconds(5))
                .untilAsserted(() -> assertThat(listLinksBody(chatId, null)).contains("\"size\":0"));
        String response = listLinksBody(chatId, null);
        assertThat(response).doesNotContain(TEST_LINK.toString());
    }

    @Test
    void shouldEvictCachedListLinksResponseAfterDeletingChat() throws Exception {
        long chatId = nextChatId();
        stubLinkClient.setLastUpdated(TEST_LINK, Instant.parse("2024-01-01T00:00:00Z"));

        assertThat(registerChat(chatId)).isEqualTo(200);
        assertThat(addLink(chatId, TEST_LINK, List.of("work"))).isEqualTo(200);
        assertThat(listLinksBody(chatId, null)).contains("\"size\":1");
        String cacheKey = cacheKey(chatId);
        assertThat(redisTemplate.hasKey(cacheKey)).isTrue();

        assertThat(deleteChat(chatId)).isEqualTo(200);

        await().atMost(Duration.ofSeconds(5))
                .untilAsserted(() -> assertThat(redisTemplate.hasKey(cacheKey)).isFalse());
    }

    @Test
    void shouldExpireCachedListLinksResponseByTtl() throws Exception {
        long chatId = nextChatId();
        stubLinkClient.setLastUpdated(TEST_LINK, Instant.parse("2024-01-01T00:00:00Z"));

        assertThat(registerChat(chatId)).isEqualTo(200);
        assertThat(addLink(chatId, TEST_LINK, List.of("work"))).isEqualTo(200);

        assertThat(listLinksBody(chatId, null)).contains("\"size\":1");
        String cacheKey = cacheKey(chatId);
        assertThat(redisTemplate.hasKey(cacheKey)).isTrue();

        await().atMost(Duration.ofSeconds(8))
                .untilAsserted(() -> assertThat(redisTemplate.hasKey(cacheKey)).isFalse());
    }

    @Test
    void shouldNotCacheTagFilteredListBecauseCacheKeyIsOnlyChatId() throws Exception {
        long chatId = nextChatId();
        URI first = URI.create("https://github.com/user/repo-tag-a");
        URI second = URI.create("https://github.com/user/repo-tag-b");
        stubLinkClient.setLastUpdated(first, Instant.parse("2024-01-01T00:00:00Z"));
        stubLinkClient.setLastUpdated(second, Instant.parse("2024-01-01T00:00:00Z"));

        assertThat(registerChat(chatId)).isEqualTo(200);
        assertThat(addLink(chatId, first, List.of("work"))).isEqualTo(200);
        assertThat(addLink(chatId, second, List.of("docs"))).isEqualTo(200);

        String response = listLinksBody(chatId, "work");

        assertThat(response).contains("\"size\":1").contains(first.toString()).doesNotContain(second.toString());
        assertThat(redisTemplate.hasKey(cacheKey(chatId))).isFalse();
    }

    protected long nextChatId() {
        return CHAT_IDS.getAndIncrement();
    }

    protected int registerChat(long chatId) throws Exception {
        return ScrapperHttpTestHelper.registerChat(mockMvc, chatId);
    }

    protected int deleteChat(long chatId) throws Exception {
        return ScrapperHttpTestHelper.deleteChat(mockMvc, chatId);
    }

    protected int addLink(long chatId, URI link, List<String> tags) throws Exception {
        return ScrapperHttpTestHelper.addLink(mockMvc, chatId, link, tags);
    }

    protected int deleteLink(long chatId, URI link) throws Exception {
        return ScrapperHttpTestHelper.deleteLink(mockMvc, chatId, link);
    }

    protected String listLinksBody(long chatId, String tag) throws Exception {
        return ScrapperHttpTestHelper.listLinksBody(mockMvc, chatId, tag);
    }

    protected boolean hasCachedValue(String key) {
        return Boolean.TRUE.equals(redisTemplate.hasKey(key));
    }

    protected String cacheKey(long chatId) {
        return ValkeyCacheConfiguration.LINK_LIST_CACHE + "::" + chatId;
    }

    protected void deleteLinksBehindApi() {
        jdbcTemplate.update("delete from subscription_filters");
        jdbcTemplate.update("delete from subscription_tags");
        jdbcTemplate.update("delete from subscriptions");
        jdbcTemplate.update("delete from links");
    }
}
