package backend.academy.linktracker.scrapper.repository.sql;

import backend.academy.linktracker.scrapper.repository.table.SubscriptionFiltersTableRepository;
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
public class SqlSubscriptionFiltersTableRepository implements SubscriptionFiltersTableRepository {
    private final NamedParameterJdbcTemplate jdbcTemplate;

    public List<String> findFilterValuesBySubscriptionId(long subscriptionId) {
        return jdbcTemplate.queryForList("""
                SELECT filter_value
                FROM subscription_filters
                WHERE subscription_id = :subscriptionId
                ORDER BY filter_value
                """, Map.of("subscriptionId", subscriptionId), String.class);
    }

    public void insert(long subscriptionId, String filterValue) {
        jdbcTemplate.update(
                """
                INSERT INTO subscription_filters (subscription_id, filter_value)
                VALUES (:subscriptionId, :filterValue)
                ON CONFLICT DO NOTHING
                """,
                new MapSqlParameterSource()
                        .addValue("subscriptionId", subscriptionId)
                        .addValue("filterValue", filterValue));
    }

    public void deleteBySubscriptionId(long subscriptionId) {
        jdbcTemplate.update("""
                DELETE FROM subscription_filters
                WHERE subscription_id = :subscriptionId
                """, Map.of("subscriptionId", subscriptionId));
    }
}
