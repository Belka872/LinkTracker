package backend.academy.linktracker.scrapper.repository.orm.jpa;

import backend.academy.linktracker.scrapper.repository.orm.entity.TagEntity;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface TagEntityRepository extends JpaRepository<TagEntity, Long> {
    Optional<TagEntity> findByName(String name);

    @Query(nativeQuery = true, value = """
            INSERT INTO tags (name)
            VALUES (:name)
            ON CONFLICT (name) DO UPDATE SET name = EXCLUDED.name
            RETURNING id
            """)
    Long upsertAndReturnId(@Param("name") String name);

    @Modifying
    @Query("""
            DELETE FROM TagEntity tagEntity
            WHERE NOT EXISTS (SELECT 1 FROM SubscriptionTagEntity subscriptionTagEntity WHERE subscriptionTagEntity.id.tagId = tagEntity.id)
            AND NOT EXISTS (SELECT 1 FROM ChatTagEntity chatTagEntity WHERE chatTagEntity.id.tagId = tagEntity.id)
            """)
    void deleteAllUnused();
}
