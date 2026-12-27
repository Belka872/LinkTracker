package backend.academy.linktracker.scrapper.repository.sql;

import backend.academy.linktracker.scrapper.repository.table.ChatsTableRepository;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@ConditionalOnProperty(prefix = "app.persistence", name = "access-type", havingValue = "SQL")
@RequiredArgsConstructor
public class SqlChatsTableRepository implements ChatsTableRepository {
    private final NamedParameterJdbcTemplate jdbcTemplate;

    public void insert(long chatId) {
        jdbcTemplate.update("""
                INSERT INTO chats (chat_id)
                VALUES (:chatId)
                """, Map.of("chatId", chatId));
    }

    public void deleteByChatId(long chatId) {
        jdbcTemplate.update("""
                DELETE FROM chats
                WHERE chat_id = :chatId
                """, Map.of("chatId", chatId));
    }

    public boolean existsByChatId(long chatId) {
        return Boolean.TRUE.equals(jdbcTemplate.queryForObject("""
                        SELECT EXISTS(
                            SELECT 1
                            FROM chats
                            WHERE chat_id = :chatId
                        )
                        """, Map.of("chatId", chatId), Boolean.class));
    }

    public Optional<Long> findIdByChatId(long chatId) {
        return Optional.ofNullable(jdbcTemplate.queryForObject("""
                        SELECT id
                        FROM chats
                        WHERE chat_id = :chatId
                        """, Map.of("chatId", chatId), Long.class));
    }

    public Optional<Long> findChatIdById(long id) {
        return Optional.ofNullable(jdbcTemplate.queryForObject("""
                        SELECT chat_id
                        FROM chats
                        WHERE id = :id
                        """, Map.of("id", id), Long.class));
    }
}
