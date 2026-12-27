package backend.academy.linktracker.scrapper.repository.orm.jpa;

import backend.academy.linktracker.scrapper.repository.orm.entity.SubscriptionEntity;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface SubscriptionEntityRepository extends JpaRepository<SubscriptionEntity, Long> {

    Optional<SubscriptionEntity> findByChat_IdAndLink_Id(long chatId, long linkId);

    List<SubscriptionEntity> findAllByChat_Id(long chatId);

    List<SubscriptionEntity> findAllBy(Pageable pageable);

    @Query(nativeQuery = true, value = """
            INSERT INTO subscriptions (chat_id, link_id)
            VALUES (:chatId, :linkId)
            ON CONFLICT (chat_id, link_id) DO UPDATE SET link_id = EXCLUDED.link_id
            RETURNING id
            """)
    Long upsertAndReturnId(@Param("chatId") long chatId, @Param("linkId") long linkId);

    @Modifying
    @Query("""
            DELETE FROM SubscriptionEntity subscriptionEntity
            WHERE subscriptionEntity.chat.id = :chatId AND subscriptionEntity.link.id = :linkId
            """)
    void deleteByChatIdAndLinkId(@Param("chatId") long chatId, @Param("linkId") long linkId);

    @Modifying
    @Query("""
            DELETE FROM SubscriptionEntity subscriptionEntity
            WHERE subscriptionEntity.chat.id = :chatId
            """)
    void deleteAllByChatId(@Param("chatId") long chatId);
}
