package backend.academy.linktracker.scrapper.repository.sql;

import backend.academy.linktracker.scrapper.repository.table.LinksTableRepository;
import backend.academy.linktracker.scrapper.repository.table.model.LinkRow;
import java.net.URI;
import java.sql.Types;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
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
public class SqlLinksTableRepository implements LinksTableRepository {
    private static final RowMapper<Long> ID_ROW_MAPPER = (rs, rowNum) -> rs.getLong("id");
    private static final RowMapper<LinkRow> ROW_MAPPER = (rs, rowNum) -> new LinkRow(
            rs.getLong("id"),
            URI.create(rs.getString("url")),
            rs.getObject("last_updated_at", OffsetDateTime.class).toInstant());

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public Optional<Long> findIdByUrl(URI url) {
        return jdbcTemplate.query("""
                        SELECT id
                        FROM links
                        WHERE url = :url
                        """, Map.of("url", url.toString()), ID_ROW_MAPPER).stream()
                .findFirst();
    }

    public Optional<LinkRow> findById(long id) {
        return jdbcTemplate.query("""
                        SELECT id, url, last_updated_at
                        FROM links
                        WHERE id = :id
                        """, Map.of("id", id), ROW_MAPPER).stream().findFirst();
    }

    @Override
    public List<LinkRow> findAll() {
        return jdbcTemplate.query("""
                SELECT id, url, last_updated_at
                FROM links
                """, ROW_MAPPER);
    }

    public long upsertAndReturnId(URI url, Instant lastUpdatedAt) {
        Long linkId = jdbcTemplate.queryForObject(
                """
                INSERT INTO links (url, last_updated_at)
                VALUES (:url, :lastUpdatedAt)
                ON CONFLICT (url) DO UPDATE
                SET last_updated_at = EXCLUDED.last_updated_at
                RETURNING id
                """,
                new MapSqlParameterSource()
                        .addValue("url", url.toString())
                        .addValue(
                                "lastUpdatedAt",
                                OffsetDateTime.ofInstant(lastUpdatedAt, ZoneOffset.UTC),
                                Types.TIMESTAMP_WITH_TIMEZONE),
                Long.class);
        if (linkId == null) {
            throw new IllegalStateException("Link identifier was not returned for " + url);
        }
        return linkId;
    }

    @Override
    public void deleteUnused() {
        jdbcTemplate.update("""
                DELETE FROM links
                WHERE NOT EXISTS (
                    SELECT 1
                    FROM subscriptions
                    WHERE subscriptions.link_id = links.id
                )
                """, Map.of());
    }
}
