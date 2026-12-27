package backend.academy.linktracker.scrapper.repository.orm;

import backend.academy.linktracker.scrapper.repository.orm.entity.SubscriptionEntity;
import backend.academy.linktracker.scrapper.repository.orm.jpa.SubscriptionEntityRepository;
import backend.academy.linktracker.scrapper.repository.table.SubscriptionsTableRepository;
import backend.academy.linktracker.scrapper.repository.table.model.SubscriptionRow;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Repository;

@Repository
@ConditionalOnProperty(prefix = "app.persistence", name = "access-type", havingValue = "ORM")
@RequiredArgsConstructor
public class OrmSubscriptionsTableRepository implements SubscriptionsTableRepository {
    private final SubscriptionEntityRepository subscriptionEntityRepository;

    @Override
    public Optional<Long> findIdByChatIdAndLinkId(long chatId, long linkId) {
        return subscriptionEntityRepository
                .findByChat_IdAndLink_Id(chatId, linkId)
                .map(SubscriptionEntity::getId);
    }

    @Override
    public Optional<SubscriptionRow> findById(long id) {
        return subscriptionEntityRepository
                .findById(id)
                .map(e -> new SubscriptionRow(
                        e.getId(), e.getChat().getId(), e.getLink().getId()));
    }

    @Override
    public List<Long> findIdsByChatId(long chatId) {
        return subscriptionEntityRepository.findAllByChat_Id(chatId).stream()
                .map(SubscriptionEntity::getId)
                .toList();
    }

    @Override
    public long upsertAndReturnId(long chatId, long linkId) {
        Long subscriptionId = subscriptionEntityRepository.upsertAndReturnId(chatId, linkId);
        if (subscriptionId == null) {
            throw new IllegalStateException("Subscription identifier was not returned");
        }
        return subscriptionId;
    }

    @Override
    public void deleteByChatIdAndLinkId(long chatId, long linkId) {
        subscriptionEntityRepository.deleteByChatIdAndLinkId(chatId, linkId);
    }

    @Override
    public void deleteAllByChatId(long chatId) {
        subscriptionEntityRepository.deleteAllByChatId(chatId);
    }

    @Override
    public List<Long> findPageIds(int limit, int offset) {
        return subscriptionEntityRepository.findAllBy(PageRequest.of(offset / Math.max(limit, 1), limit)).stream()
                .map(SubscriptionEntity::getId)
                .toList();
    }
}
