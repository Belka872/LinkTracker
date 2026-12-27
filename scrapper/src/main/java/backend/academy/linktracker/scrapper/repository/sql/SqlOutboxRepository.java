package backend.academy.linktracker.scrapper.repository.sql;

import backend.academy.linktracker.scrapper.outbox.OutboxMessage;
import backend.academy.linktracker.scrapper.outbox.OutboxMessageStatus;
import backend.academy.linktracker.scrapper.repository.table.OutboxRepository;
import backend.academy.linktracker.scrapper.util.DateTimeUtils;
import java.sql.Types;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class SqlOutboxRepository implements OutboxRepository {
    private static final RowMapper<OutboxMessage> ROW_MAPPER = (rs, rowNum) -> new OutboxMessage(
            rs.getObject("id", UUID.class),
            rs.getLong("aggregate_id"),
            rs.getString("topic"),
            rs.getString("message_key"),
            rs.getString("payload"),
            OutboxMessageStatus.valueOf(rs.getString("status")),
            rs.getInt("attempts"),
            DateTimeUtils.toInstant(rs.getObject("created_at", OffsetDateTime.class)),
            DateTimeUtils.toInstant(rs.getObject("next_attempt_at", OffsetDateTime.class)),
            DateTimeUtils.toInstant(rs.getObject("sent_at", OffsetDateTime.class)),
            rs.getString("last_error"));

    private final NamedParameterJdbcTemplate jdbcTemplate;

    @Override
    public void insert(OutboxMessage message) {
        jdbcTemplate.update(
                """
                INSERT INTO outbox_messages (
                    id, aggregate_id, topic, message_key, payload, status, attempts,
                    created_at, next_attempt_at, sent_at, last_error
                ) VALUES (
                    :id, :aggregateId, :topic, :messageKey, CAST(:payload AS jsonb), :status, :attempts,
                    :createdAt, :nextAttemptAt, :sentAt, :lastError
                )
                """,
                new MapSqlParameterSource()
                        .addValue("id", message.id())
                        .addValue("aggregateId", message.aggregateId())
                        .addValue("topic", message.topic())
                        .addValue("messageKey", message.messageKey())
                        .addValue("payload", message.payload())
                        .addValue("status", message.status().name())
                        .addValue("attempts", message.attempts())
                        .addValue(
                                "createdAt",
                                DateTimeUtils.offsetDateTime(message.createdAt()),
                                Types.TIMESTAMP_WITH_TIMEZONE)
                        .addValue(
                                "nextAttemptAt",
                                DateTimeUtils.offsetDateTime(message.nextAttemptAt()),
                                Types.TIMESTAMP_WITH_TIMEZONE)
                        .addValue(
                                "sentAt", DateTimeUtils.offsetDateTime(message.sentAt()), Types.TIMESTAMP_WITH_TIMEZONE)
                        .addValue("lastError", message.lastError()));
    }

    @Override
    public List<OutboxMessage> findReadyForPublishing(int limit) {
        return jdbcTemplate.query(
                """
            SELECT id, aggregate_id, topic, message_key, payload::text AS payload, status, attempts,
                   created_at, next_attempt_at, sent_at, last_error
            FROM outbox_messages
            WHERE status = :status
              AND next_attempt_at <= :now
            ORDER BY created_at, id
            LIMIT :limit
            FOR UPDATE SKIP LOCKED
            """,
                new MapSqlParameterSource()
                        .addValue("limit", limit)
                        .addValue("status", OutboxMessageStatus.NEW.name())
                        .addValue("now", DateTimeUtils.offsetDateTime(Instant.now()), Types.TIMESTAMP_WITH_TIMEZONE),
                ROW_MAPPER);
    }

    @Override
    public Optional<OutboxMessage> findById(UUID id) {
        return jdbcTemplate.query("""
            SELECT id, aggregate_id, topic, message_key, payload::text AS payload, status, attempts,
                   created_at, next_attempt_at, sent_at, last_error
            FROM outbox_messages
            WHERE id = :id
            """, Map.of("id", id), ROW_MAPPER).stream().findFirst();
    }

    @Override
    public void markSent(UUID id, Instant sentAt) {
        jdbcTemplate.update(
                """
                UPDATE outbox_messages
                SET status = :status, sent_at = :sentAt, last_error = NULL
                WHERE id = :id
                """,
                new MapSqlParameterSource()
                        .addValue("id", id)
                        .addValue("status", OutboxMessageStatus.SENT.name())
                        .addValue("sentAt", DateTimeUtils.offsetDateTime(sentAt), Types.TIMESTAMP_WITH_TIMEZONE));
    }

    @Override
    public void markFailedAttempt(UUID id, int attempts, Instant nextAttemptAt, String lastError) {
        jdbcTemplate.update(
                """
                UPDATE outbox_messages
                SET attempts = :attempts,
                    next_attempt_at = :nextAttemptAt,
                    last_error = :lastError
                WHERE id = :id
                """,
                new MapSqlParameterSource()
                        .addValue("id", id)
                        .addValue("attempts", attempts)
                        .addValue(
                                "nextAttemptAt",
                                DateTimeUtils.offsetDateTime(nextAttemptAt),
                                Types.TIMESTAMP_WITH_TIMEZONE)
                        .addValue("lastError", lastError));
    }

    @Override
    public void markFailedPermanently(UUID id, int attempts, String lastError) {
        jdbcTemplate.update(
                """
                UPDATE outbox_messages
                SET status = :status,
                    attempts = :attempts,
                    last_error = :lastError
                WHERE id = :id
                """,
                new MapSqlParameterSource()
                        .addValue("id", id)
                        .addValue("status", OutboxMessageStatus.FAILED.name())
                        .addValue("attempts", attempts)
                        .addValue("lastError", lastError));
    }
}
