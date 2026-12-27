package backend.academy.linktracker.scrapper.repository.orm;

import backend.academy.linktracker.scrapper.repository.orm.jpa.SubscriptionFilterEntityRepository;
import backend.academy.linktracker.scrapper.repository.table.SubscriptionFiltersTableRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

@Repository
@ConditionalOnProperty(prefix = "app.persistence", name = "access-type", havingValue = "ORM")
@RequiredArgsConstructor
public class OrmSubscriptionFiltersTableRepository implements SubscriptionFiltersTableRepository {
    private final SubscriptionFilterEntityRepository subscriptionFilterEntityRepository;

    @Override
    public List<String> findFilterValuesBySubscriptionId(long subscriptionId) {
        return subscriptionFilterEntityRepository.findAllByIdSubscriptionId(subscriptionId).stream()
                .map(e -> e.getId().getFilterValue())
                .toList();
    }

    @Override
    public void insert(long subscriptionId, String filterValue) {
        subscriptionFilterEntityRepository.insert(subscriptionId, filterValue);
    }

    @Override
    public void deleteBySubscriptionId(long subscriptionId) {
        subscriptionFilterEntityRepository.deleteBySubscriptionId(subscriptionId);
    }
}
