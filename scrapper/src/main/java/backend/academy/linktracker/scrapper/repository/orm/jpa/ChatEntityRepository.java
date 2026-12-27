package backend.academy.linktracker.scrapper.repository.orm.jpa;

import backend.academy.linktracker.scrapper.repository.orm.entity.ChatEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface ChatEntityRepository extends JpaRepository<ChatEntity, Long> {
    boolean existsByChatId(long chatId);

    Optional<ChatEntity> findByChatId(long chatId);

    @Modifying
    @Query("DELETE FROM ChatEntity chatEntity WHERE chatEntity.chatId = :chatId")
    void deleteByChatId(@Param("chatId") long chatId);
}
