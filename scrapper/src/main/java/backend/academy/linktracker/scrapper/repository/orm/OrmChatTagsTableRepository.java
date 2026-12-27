package backend.academy.linktracker.scrapper.repository.orm;

import backend.academy.linktracker.scrapper.repository.orm.jpa.ChatTagEntityRepository;
import backend.academy.linktracker.scrapper.repository.table.ChatTagsTableRepository;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

@Repository
@ConditionalOnProperty(prefix = "app.persistence", name = "access-type", havingValue = "ORM")
@RequiredArgsConstructor
public class OrmChatTagsTableRepository implements ChatTagsTableRepository {
    private final ChatTagEntityRepository chatTagEntityRepository;

    @Override
    public List<Long> findTagIdsByChatId(long chatId) {
        return chatTagEntityRepository.findAllByIdChatId(chatId).stream()
                .map(e -> e.getId().getTagId())
                .toList();
    }

    @Override
    public boolean existsByChatIdAndTagId(long chatId, long tagId) {
        return chatTagEntityRepository.existsByIdChatIdAndIdTagId(chatId, tagId);
    }

    @Override
    public void insert(long chatId, long tagId) {
        chatTagEntityRepository.insert(chatId, tagId);
    }

    @Override
    public void deleteByChatIdAndTagId(long chatId, long tagId) {
        chatTagEntityRepository.deleteByChatIdAndTagId(chatId, tagId);
    }

    @Override
    public void deleteAllByChatId(long chatId) {
        chatTagEntityRepository.deleteAllByChatId(chatId);
    }
}
