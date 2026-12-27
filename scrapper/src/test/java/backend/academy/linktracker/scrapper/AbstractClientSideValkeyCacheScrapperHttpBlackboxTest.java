package backend.academy.linktracker.scrapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import backend.academy.linktracker.scrapper.configuration.ListLinksClientSideValkeyCache;
import backend.academy.linktracker.scrapper.configuration.ValkeyCacheConfiguration;
import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.CacheManager;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.TestPropertySource;

@TestPropertySource(properties = "app.valkey.cache.client-side-enabled=true")
abstract class AbstractClientSideValkeyCacheScrapperHttpBlackboxTest extends AbstractScrapperHttpBlackboxTest {

    @Autowired
    private CacheManager cacheManager;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Test
    void shouldUseClientSideLocalCacheAfterValkeyWarmup() throws Exception {
        URI link = URI.create("https://github.com/user/client-side-cache");
        stubLinkClient.setLastUpdated(link, Instant.parse("2024-01-01T00:00:00Z"));

        assertThat(registerChat(72L)).isEqualTo(200);
        assertThat(addLink(72L, link, List.of("work"))).isEqualTo(200);

        String firstResponse = listLinksBody(72L, null);
        deleteLinksBehindApi();
        String secondResponse = listLinksBody(72L, null);

        assertThat(firstResponse).contains("\"size\":1").contains(link.toString());
        assertThat(secondResponse).isEqualTo(firstResponse);
        assertThat(linkListCache().getNativeCache()).isNotNull();
    }

    @Test
    void shouldEvictClientSideLocalCacheAfterAddingLink() throws Exception {
        URI first = URI.create("https://github.com/user/client-side-cache-a");
        URI second = URI.create("https://github.com/user/client-side-cache-b");
        stubLinkClient.setLastUpdated(first, Instant.parse("2024-01-01T00:00:00Z"));
        stubLinkClient.setLastUpdated(second, Instant.parse("2024-01-01T00:00:00Z"));

        assertThat(registerChat(73L)).isEqualTo(200);
        assertThat(addLink(73L, first, List.of("work"))).isEqualTo(200);
        assertThat(listLinksBody(73L, null)).contains("\"size\":1");

        assertThat(addLink(73L, second, List.of("docs"))).isEqualTo(200);
        String response = listLinksBody(73L, null);

        assertThat(response).contains("\"size\":2").contains(first.toString()).contains(second.toString());
    }

    @Test
    void shouldInvalidateClientSideLocalCacheWhenValkeyKeyChanges() throws Exception {
        URI link = URI.create("https://github.com/user/client-side-cache-invalidation");
        stubLinkClient.setLastUpdated(link, Instant.parse("2024-01-01T00:00:00Z"));

        assertThat(registerChat(74L)).isEqualTo(200);
        assertThat(addLink(74L, link, List.of("work"))).isEqualTo(200);
        assertThat(listLinksBody(74L, null)).contains("\"size\":1").contains(link.toString());

        redisTemplate.opsForValue().set("74", "{\"links\":[],\"size\":0}", Duration.ofSeconds(10));

        await().atMost(Duration.ofSeconds(3))
                .untilAsserted(() -> assertThat(listLinksBody(74L, null)).contains("\"size\":0"));
    }

    private ListLinksClientSideValkeyCache linkListCache() {
        return (ListLinksClientSideValkeyCache) cacheManager.getCache(ValkeyCacheConfiguration.LINK_LIST_CACHE);
    }

    @Override
    protected String cacheKey(long chatId) {
        return String.valueOf(chatId);
    }
}
