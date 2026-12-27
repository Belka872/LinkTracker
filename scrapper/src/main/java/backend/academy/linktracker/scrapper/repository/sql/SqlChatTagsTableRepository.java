package backend.academy.linktracker.scrapper.repository.sql;

import backend.academy.linktracker.scrapper.repository.table.ChatTagsTableRepository;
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
public class SqlChatTagsTableRepository implements ChatTagsTableRepository {
    private final NamedParameterJdbcTemplate jdbcTemplate;

    public List<Long> findTagIdsByChatId(long chatId) {
        return jdbcTemplate.queryForList("""
                SELECT tag_id
                FROM chat_tags
                WHERE chat_id = :chatId
                ORDER BY tag_id
                """, Map.of("chatId", chatId), Long.class);
    }

    public boolean existsByChatIdAndTagId(long chatId, long tagId) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject(
                """
                        SELECT EXISTS(
                            SELECT 1
                            FROM chat_tags
                            WHERE chat_id = :chatId AND tag_id = :tagId
                        )
                        """, new MapSqlParameterSource().addValue("chatId", chatId).addValue("tagId", tagId), Boolean.class));
    }

    public void insert(long chatId, long tagId) {
        jdbcTemplate.update(
                """
                INSERT INTO chat_tags (chat_id, tag_id)
                VALUES (:chatId, :tagId)
                ON CONFLICT DO NOTHING
                """, new MapSqlParameterSource().addValue("chatId", chatId).addValue("tagId", tagId));
    }

    public void deleteByChatIdAndTagId(long chatId, long tagId) {
        jdbcTemplate.update(
                """
                DELETE FROM chat_tags
                WHERE chat_id = :chatId AND tag_id = :tagId
                """, new MapSqlParameterSource().addValue("chatId", chatId).addValue("tagId", tagId));
    }

    public void deleteAllByChatId(long chatId) {
        jdbcTemplate.update("""
                DELETE FROM chat_tags
                WHERE chat_id = :chatId
                """, Map.of("chatId", chatId));
    }
}
