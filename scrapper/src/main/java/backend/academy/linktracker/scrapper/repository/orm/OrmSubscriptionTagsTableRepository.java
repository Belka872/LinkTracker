package backend.academy.linktracker.scrapper.repository.orm;

import backend.academy.linktracker.scrapper.repository.orm.jpa.SubscriptionTagEntityRepository;
import backend.academy.linktracker.scrapper.repository.table.SubscriptionTagsTableRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

@Repository
@ConditionalOnProperty(prefix = "app.persistence", name = "access-type", havingValue = "ORM")
@RequiredArgsConstructor
public class OrmSubscriptionTagsTableRepository implements SubscriptionTagsTableRepository {
    private final SubscriptionTagEntityRepository subscriptionTagEntityRepository;

    @Override
    public List<Long> findTagIdsBySubscriptionId(long subscriptionId) {
        return subscriptionTagEntityRepository.findAllByIdSubscriptionId(subscriptionId).stream()
                .map(e -> e.getId().getTagId())
                .toList();
    }

    @Override
    public void insert(long subscriptionId, long tagId) {
        subscriptionTagEntityRepository.insert(subscriptionId, tagId);
    }

    @Override
    public void deleteBySubscriptionId(long subscriptionId) {
        subscriptionTagEntityRepository.deleteBySubscriptionId(subscriptionId);
    }

    @Override
    public void deleteBySubscriptionIdAndTagId(long subscriptionId, long tagId) {
        subscriptionTagEntityRepository.deleteBySubscriptionIdAndTagId(subscriptionId, tagId);
    }
}
