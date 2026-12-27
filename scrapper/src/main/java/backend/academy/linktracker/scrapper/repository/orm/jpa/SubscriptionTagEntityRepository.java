package backend.academy.linktracker.scrapper.repository.orm.jpa;

import backend.academy.linktracker.scrapper.repository.orm.entity.SubscriptionTagEntity;
import backend.academy.linktracker.scrapper.repository.orm.entity.SubscriptionTagId;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface SubscriptionTagEntityRepository extends JpaRepository<SubscriptionTagEntity, SubscriptionTagId> {

    List<SubscriptionTagEntity> findAllByIdSubscriptionId(long subscriptionId);

    @Modifying
    @Query("""
            DELETE FROM SubscriptionTagEntity subscriptionTagEntity
            WHERE subscriptionTagEntity.id.subscriptionId = :subId
            """)
    void deleteBySubscriptionId(@Param("subId") long subscriptionId);

    @Modifying
    @Query("""
            DELETE FROM SubscriptionTagEntity subscriptionTagEntity
            WHERE subscriptionTagEntity.id.subscriptionId = :subId AND subscriptionTagEntity.id.tagId = :tagId
            """)
    void deleteBySubscriptionIdAndTagId(@Param("subId") long subscriptionId, @Param("tagId") long tagId);

    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO subscription_tags (subscription_id, tag_id)
            VALUES (:subId, :tagId)
            ON CONFLICT DO NOTHING
            """)
    void insert(@Param("subId") long subscriptionId, @Param("tagId") long tagId);
}
