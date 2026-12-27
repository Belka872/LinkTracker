package backend.academy.linktracker.scrapper;

import static org.assertj.core.api.Assertions.assertThat;

import backend.academy.linktracker.scrapper.repository.table.ChatTagsTableRepository;
import backend.academy.linktracker.scrapper.repository.table.ChatsTableRepository;
import backend.academy.linktracker.scrapper.repository.table.LinksTableRepository;
import backend.academy.linktracker.scrapper.repository.table.SubscriptionFiltersTableRepository;
import backend.academy.linktracker.scrapper.repository.table.SubscriptionTagsTableRepository;
import backend.academy.linktracker.scrapper.repository.table.SubscriptionsTableRepository;
import backend.academy.linktracker.scrapper.repository.table.TagsTableRepository;
import java.net.URI;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest(
        classes = {ScrapperApplication.class, TestcontainersConfiguration.class, PersistenceTestConfiguration.class},
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {"app.persistence.access-type=ORM"})
@ActiveProfiles("test")
@Transactional
class OrmJoinTableRepositoriesIntegrationTest {
    private static final Instant LAST_UPDATED_AT = Instant.parse("2024-01-01T00:00:00Z");

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ChatsTableRepository chatsTableRepository;

    @Autowired
    private TagsTableRepository tagsTableRepository;

    @Autowired
    private LinksTableRepository linksTableRepository;

    @Autowired
    private SubscriptionsTableRepository subscriptionsTableRepository;

    @Autowired
    private ChatTagsTableRepository chatTagsTableRepository;

    @Autowired
    private SubscriptionTagsTableRepository subscriptionTagsTableRepository;

    @Autowired
    private SubscriptionFiltersTableRepository subscriptionFiltersTableRepository;

    @BeforeEach
    void cleanDatabase() {
        TestDatabaseCleaner.truncate(
                jdbcTemplate, "chat_tags, subscription_tags, subscription_filters, subscriptions, tags, links, chats");
    }

    @Test
    void shouldManageChatTagsWithIdempotentInsertAndDeleteOperations() {
        long chatDbId = createChatDbId(1001L);
        long firstTagId = createTagId("alpha");
        long secondTagId = createTagId("beta");

        chatTagsTableRepository.insert(chatDbId, secondTagId);
        chatTagsTableRepository.insert(chatDbId, firstTagId);
        chatTagsTableRepository.insert(chatDbId, firstTagId);

        assertThat(chatTagsTableRepository.findTagIdsByChatId(chatDbId))
                .containsExactlyInAnyOrder(firstTagId, secondTagId);
        assertThat(chatTagsTableRepository.existsByChatIdAndTagId(chatDbId, firstTagId))
                .isTrue();

        chatTagsTableRepository.deleteByChatIdAndTagId(chatDbId, firstTagId);
        assertThat(chatTagsTableRepository.findTagIdsByChatId(chatDbId)).containsExactly(secondTagId);
        assertThat(chatTagsTableRepository.existsByChatIdAndTagId(chatDbId, firstTagId))
                .isFalse();

        chatTagsTableRepository.deleteAllByChatId(chatDbId);
        assertThat(chatTagsTableRepository.findTagIdsByChatId(chatDbId)).isEmpty();
    }

    @Test
    void shouldManageSubscriptionTagsWithIdempotentInsertAndDeleteOperations() {
        long chatDbId = createChatDbId(1002L);
        long subscriptionId = createSubscriptionId(chatDbId, "https://github.com/user/subscription-tags");
        long firstTagId = createTagId("backend");
        long secondTagId = createTagId("docs");

        subscriptionTagsTableRepository.insert(subscriptionId, secondTagId);
        subscriptionTagsTableRepository.insert(subscriptionId, firstTagId);
        subscriptionTagsTableRepository.insert(subscriptionId, firstTagId);

        assertThat(subscriptionTagsTableRepository.findTagIdsBySubscriptionId(subscriptionId))
                .containsExactlyInAnyOrder(firstTagId, secondTagId);

        subscriptionTagsTableRepository.deleteBySubscriptionIdAndTagId(subscriptionId, firstTagId);
        assertThat(subscriptionTagsTableRepository.findTagIdsBySubscriptionId(subscriptionId))
                .containsExactly(secondTagId);

        subscriptionTagsTableRepository.deleteBySubscriptionId(subscriptionId);
        assertThat(subscriptionTagsTableRepository.findTagIdsBySubscriptionId(subscriptionId))
                .isEmpty();
    }

    @Test
    void shouldManageSubscriptionFiltersWithIdempotentInsertAndDeleteOperations() {
        long chatDbId = createChatDbId(1003L);
        long subscriptionId = createSubscriptionId(chatDbId, "https://github.com/user/subscription-filters");

        subscriptionFiltersTableRepository.insert(subscriptionId, "type=repo");
        subscriptionFiltersTableRepository.insert(subscriptionId, "lang=java");
        subscriptionFiltersTableRepository.insert(subscriptionId, "lang=java");

        assertThat(subscriptionFiltersTableRepository.findFilterValuesBySubscriptionId(subscriptionId))
                .containsExactlyInAnyOrder("lang=java", "type=repo");

        subscriptionFiltersTableRepository.deleteBySubscriptionId(subscriptionId);
        assertThat(subscriptionFiltersTableRepository.findFilterValuesBySubscriptionId(subscriptionId))
                .isEmpty();
    }

    private long createChatDbId(long chatId) {
        chatsTableRepository.insert(chatId);
        return chatsTableRepository.findIdByChatId(chatId).orElseThrow();
    }

    private long createTagId(String name) {
        return tagsTableRepository.upsertAndReturnId(name);
    }

    private long createSubscriptionId(long chatDbId, String url) {
        long linkId = linksTableRepository.upsertAndReturnId(URI.create(url), LAST_UPDATED_AT);
        return subscriptionsTableRepository.upsertAndReturnId(chatDbId, linkId);
    }
}
