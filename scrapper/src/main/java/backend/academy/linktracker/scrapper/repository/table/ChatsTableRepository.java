package backend.academy.linktracker.scrapper.repository.table;

import java.util.Optional;

public interface ChatsTableRepository {

    void insert(long chatId);

    void deleteByChatId(long chatId);

    boolean existsByChatId(long chatId);

    Optional<Long> findIdByChatId(long chatId);

    Optional<Long> findChatIdById(long id);
}
