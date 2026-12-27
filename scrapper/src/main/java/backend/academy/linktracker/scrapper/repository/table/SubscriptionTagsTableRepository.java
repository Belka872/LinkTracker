package backend.academy.linktracker.scrapper.repository.table;

import java.util.List;

public interface SubscriptionTagsTableRepository {

    List<Long> findTagIdsBySubscriptionId(long subscriptionId);

    void insert(long subscriptionId, long tagId);

    void deleteBySubscriptionId(long subscriptionId);

    void deleteBySubscriptionIdAndTagId(long subscriptionId, long tagId);
}
