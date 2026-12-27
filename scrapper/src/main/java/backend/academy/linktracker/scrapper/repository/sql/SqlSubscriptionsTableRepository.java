package backend.academy.linktracker.scrapper.repository.sql;

import backend.academy.linktracker.scrapper.repository.table.SubscriptionsTableRepository;
import backend.academy.linktracker.scrapper.repository.table.model.SubscriptionRow;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@ConditionalOnProperty(prefix = "app.persistence", name = "access-type", havingValue = "SQL")
@RequiredArgsConstructor
public class SqlSubscriptionsTableRepository implements SubscriptionsTableRepository {
    private static final RowMapper<Long> ID_ROW_MAPPER = (rs, rowNum) -> rs.getLong("id");
    private static final RowMapper<SubscriptionRow> ROW_MAPPER =
            (rs, rowNum) -> new SubscriptionRow(rs.getLong("id"), rs.getLong("chat_id"), rs.getLong("link_id"));

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public Optional<Long> findIdByChatIdAndLinkId(long chatId, long linkId) {
        return jdbcTemplate
                .query(
                        """
                        SELECT id
                        FROM subscriptions
                        WHERE chat_id = :chatId AND link_id = :linkId
                        """,
                        new MapSqlParameterSource().addValue("chatId", chatId).addValue("linkId", linkId),
                        ID_ROW_MAPPER)
                .stream()
                .findFirst();
    }

    public Optional<SubscriptionRow> findById(long id) {
        return jdbcTemplate.query("""
                        SELECT id, chat_id, link_id
                        FROM subscriptions
                        WHERE id = :id
                        """, Map.of("id", id), ROW_MAPPER).stream().findFirst();
    }

    public List<Long> findIdsByChatId(long chatId) {
        return jdbcTemplate.queryForList("""
                SELECT id
                FROM subscriptions
                WHERE chat_id = :chatId
                ORDER BY id
                """, Map.of("chatId", chatId), Long.class);
    }

    public long upsertAndReturnId(long chatId, long linkId) {
        Long subscriptionId = jdbcTemplate.queryForObject(
                """
                INSERT INTO subscriptions (chat_id, link_id)
                VALUES (:chatId, :linkId)
                ON CONFLICT (chat_id, link_id) DO UPDATE
                SET link_id = EXCLUDED.link_id
                RETURNING id
                """, new MapSqlParameterSource().addValue("chatId", chatId).addValue("linkId", linkId), Long.class);
        if (subscriptionId == null) {
            throw new IllegalStateException("Subscription identifier was not returned");
        }
        return subscriptionId;
    }

    public void deleteByChatIdAndLinkId(long chatId, long linkId) {
        jdbcTemplate.update(
                """
                DELETE FROM subscriptions
                WHERE chat_id = :chatId AND link_id = :linkId
                """, new MapSqlParameterSource().addValue("chatId", chatId).addValue("linkId", linkId));
    }

    public void deleteAllByChatId(long chatId) {
        jdbcTemplate.update("""
                DELETE FROM subscriptions
                WHERE chat_id = :chatId
                """, Map.of("chatId", chatId));
    }

    public List<Long> findPageIds(int limit, int offset) {
        return jdbcTemplate.queryForList(
                """
                SELECT id
                FROM subscriptions
                ORDER BY id
                LIMIT :limit
                OFFSET :offset
                """, new MapSqlParameterSource().addValue("limit", limit).addValue("offset", offset), Long.class);
    }
}
