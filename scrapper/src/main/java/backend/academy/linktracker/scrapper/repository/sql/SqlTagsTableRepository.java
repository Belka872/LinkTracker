package backend.academy.linktracker.scrapper.repository.sql;

import backend.academy.linktracker.scrapper.repository.table.TagsTableRepository;
import backend.academy.linktracker.scrapper.repository.table.model.TagRow;
import java.util.Collection;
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
public class SqlTagsTableRepository implements TagsTableRepository {
    private static final RowMapper<Long> ID_ROW_MAPPER = (rs, rowNum) -> rs.getLong("id");
    private static final RowMapper<TagRow> ROW_MAPPER =
            (rs, rowNum) -> new TagRow(rs.getLong("id"), rs.getString("name"));

    private final NamedParameterJdbcTemplate jdbcTemplate;

    public Optional<Long> findIdByName(String name) {
        return jdbcTemplate.query("""
                        SELECT id
                        FROM tags
                        WHERE name = :name
                        """, Map.of("name", name), ID_ROW_MAPPER).stream()
                .findFirst();
    }

    public Optional<TagRow> findById(long id) {
        return jdbcTemplate.query("""
                        SELECT id, name
                        FROM tags
                        WHERE id = :id
                        """, Map.of("id", id), ROW_MAPPER).stream().findFirst();
    }

    public List<TagRow> findAllByIds(Collection<Long> ids) {
        if (ids.isEmpty()) {
            return List.of();
        }
        return jdbcTemplate.query("""
                SELECT id, name
                FROM tags
                WHERE id IN (:ids)
                ORDER BY name
                """, new MapSqlParameterSource().addValue("ids", ids), ROW_MAPPER);
    }

    public long upsertAndReturnId(String name) {
        Long tagId = jdbcTemplate.queryForObject("""
                INSERT INTO tags (name)
                VALUES (:name)
                ON CONFLICT (name) DO UPDATE
                SET name = EXCLUDED.name
                RETURNING id
                """, Map.of("name", name), Long.class);
        if (tagId == null) {
            throw new IllegalStateException("Tag identifier was not returned for " + name);
        }
        return tagId;
    }

    @Override
    public void deleteUnused() {
        jdbcTemplate.update("""
                DELETE FROM tags
                WHERE NOT EXISTS (
                    SELECT 1
                    FROM subscription_tags
                    WHERE subscription_tags.tag_id = tags.id
                )
                  AND NOT EXISTS (
                    SELECT 1
                    FROM chat_tags
                    WHERE chat_tags.tag_id = tags.id
                )
                """, Map.of());
    }
}
