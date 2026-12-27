package backend.academy.linktracker.scrapper.repository.table;

import java.util.List;

public interface ChatTagsTableRepository {

    List<Long> findTagIdsByChatId(long chatId);

    boolean existsByChatIdAndTagId(long chatId, long tagId);

    void insert(long chatId, long tagId);

    void deleteByChatIdAndTagId(long chatId, long tagId);

    void deleteAllByChatId(long chatId);
}
