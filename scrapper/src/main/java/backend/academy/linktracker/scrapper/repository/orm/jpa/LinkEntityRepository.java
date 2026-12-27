package backend.academy.linktracker.scrapper.repository.orm.jpa;

import backend.academy.linktracker.scrapper.repository.orm.entity.LinkEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface LinkEntityRepository extends JpaRepository<LinkEntity, Long> {
    Optional<LinkEntity> findByUrl(String url);

    @Query(nativeQuery = true, value = """
            INSERT INTO links (url, last_updated_at)
            VALUES (:url, :lastUpdatedAt)
            ON CONFLICT (url) DO UPDATE SET last_updated_at = EXCLUDED.last_updated_at
            RETURNING id
            """)
    Long upsertAndReturnId(@Param("url") String url, @Param("lastUpdatedAt") java.time.Instant lastUpdatedAt);

    @Modifying
    @Query("""
            DELETE FROM LinkEntity linkEntity
            WHERE NOT EXISTS (SELECT 1 FROM SubscriptionEntity subscriptionEntity WHERE subscriptionEntity.link.id = linkEntity.id)
            """)
    void deleteAllUnused();
}
