package backend.academy.linktracker.scrapper.repository.sql;

import backend.academy.linktracker.scrapper.repository.table.SubscriptionTagsTableRepository;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@ConditionalOnProperty(prefix = "app.persistence", name = "access-type", havingValue = "SQL")
@RequiredArgsConstructor
public class SqlSubscriptionTagsTableRepository implements SubscriptionTagsTableRepository {
    private final NamedParameterJdbcTemplate jdbcTemplate;

    public List<Long> findTagIdsBySubscriptionId(long subscriptionId) {
        return jdbcTemplate.queryForList("""
                SELECT tag_id
                FROM subscription_tags
                WHERE subscription_id = :subscriptionId
                ORDER BY tag_id
                """, Map.of("subscriptionId", subscriptionId), Long.class);
    }

    public void insert(long subscriptionId, long tagId) {
        jdbcTemplate.update(
                """
                INSERT INTO subscription_tags (subscription_id, tag_id)
                VALUES (:subscriptionId, :tagId)
                ON CONFLICT DO NOTHING
                """,
                new MapSqlParameterSource()
                        .addValue("subscriptionId", subscriptionId)
                        .addValue("tagId", tagId));
    }

    public void deleteBySubscriptionId(long subscriptionId) {
        jdbcTemplate.update("""
                DELETE FROM subscription_tags
                WHERE subscription_id = :subscriptionId
                """, Map.of("subscriptionId", subscriptionId));
    }

    public void deleteBySubscriptionIdAndTagId(long subscriptionId, long tagId) {
        jdbcTemplate.update(
                """
                DELETE FROM subscription_tags
                WHERE subscription_id = :subscriptionId AND tag_id = :tagId
                """,
                new MapSqlParameterSource()
                        .addValue("subscriptionId", subscriptionId)
                        .addValue("tagId", tagId));
    }
}
