package backend.academy.linktracker.scrapper.repository.orm.jpa;

import backend.academy.linktracker.scrapper.repository.orm.entity.SubscriptionFilterEntity;
import backend.academy.linktracker.scrapper.repository.orm.entity.SubscriptionFilterId;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface SubscriptionFilterEntityRepository
        extends JpaRepository<SubscriptionFilterEntity, SubscriptionFilterId> {

    List<SubscriptionFilterEntity> findAllByIdSubscriptionId(long subscriptionId);

    @Modifying
    @Query("""
            DELETE FROM SubscriptionFilterEntity subscriptionFilterEntity
            WHERE subscriptionFilterEntity.id.subscriptionId = :subId
            """)
    void deleteBySubscriptionId(@Param("subId") long subscriptionId);

    @Modifying
    @Query(nativeQuery = true, value = """
            INSERT INTO subscription_filters (subscription_id, filter_value)
            VALUES (:subId, :filterValue)
            ON CONFLICT DO NOTHING
            """)
    void insert(@Param("subId") long subscriptionId, @Param("filterValue") String filterValue);
}
