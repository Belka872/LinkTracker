package backend.academy.linktracker.scrapper.repository.table;

import java.util.List;

public interface SubscriptionFiltersTableRepository {

    List<String> findFilterValuesBySubscriptionId(long subscriptionId);

    void insert(long subscriptionId, String filterValue);

    void deleteBySubscriptionId(long subscriptionId);
}
