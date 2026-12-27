package backend.academy.linktracker.scrapper.repository.orm.jpa;

import backend.academy.linktracker.scrapper.repository.orm.entity.ChatTagEntity;
import backend.academy.linktracker.scrapper.repository.orm.entity.ChatTagId;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface ChatTagEntityRepository extends JpaRepository<ChatTagEntity, ChatTagId> {

    List<ChatTagEntity> findAllByIdChatId(long chatId);

    boolean existsByIdChatIdAndIdTagId(long chatId, long tagId);

    @Modifying
    @Query("""
            DELETE FROM ChatTagEntity chatTagEntity
            WHERE chatTagEntity.id.chatId = :chatId AND chatTagEntity.id.tagId = :tagId
            """)
    void deleteByChatIdAndTagId(@Param("chatId") long chatId, @Param("tagId") long tagId);

    @Modifying
    @Query("""
            DELETE FROM ChatTagEntity chatTagEntity
            WHERE chatTagEntity.id.chatId = :chatId
            """)
    void deleteAllByChatId(@Param("chatId") long chatId);

    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO chat_tags (chat_id, tag_id)
            VALUES (:chatId, :tagId)
            ON CONFLICT DO NOTHING
            """)
    void insert(@Param("chatId") long chatId, @Param("tagId") long tagId);
}
