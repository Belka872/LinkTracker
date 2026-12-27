package backend.academy.linktracker.scrapper.repository.table;

import backend.academy.linktracker.scrapper.repository.table.model.SubscriptionRow;
import java.util.List;
import java.util.Optional;

public interface SubscriptionsTableRepository {

    Optional<Long> findIdByChatIdAndLinkId(long chatId, long linkId);

    Optional<SubscriptionRow> findById(long id);

    List<Long> findIdsByChatId(long chatId);

    long upsertAndReturnId(long chatId, long linkId);

    void deleteByChatIdAndLinkId(long chatId, long linkId);

    void deleteAllByChatId(long chatId);

    List<Long> findPageIds(int limit, int offset);
}
