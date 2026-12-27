package backend.academy.linktracker.scrapper.repository.orm;

import backend.academy.linktracker.scrapper.repository.orm.entity.ChatEntity;
import backend.academy.linktracker.scrapper.repository.orm.jpa.ChatEntityRepository;
import backend.academy.linktracker.scrapper.repository.table.ChatsTableRepository;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Repository;

@Repository
@ConditionalOnProperty(prefix = "app.persistence", name = "access-type", havingValue = "ORM")
@RequiredArgsConstructor
public class OrmChatsTableRepository implements ChatsTableRepository {
    private final ChatEntityRepository chatEntityRepository;

    @Override
    public void insert(long chatId) {
        ChatEntity chat = new ChatEntity();
        chat.setChatId(chatId);
        chatEntityRepository.save(chat);
    }

    @Override
    public void deleteByChatId(long chatId) {
        chatEntityRepository.deleteByChatId(chatId);
    }

    @Override
    public boolean existsByChatId(long chatId) {
        return chatEntityRepository.existsByChatId(chatId);
    }

    @Override
    public Optional<Long> findIdByChatId(long chatId) {
        return chatEntityRepository.findByChatId(chatId).map(ChatEntity::getId);
    }

    @Override
    public Optional<Long> findChatIdById(long id) {
        return chatEntityRepository.findById(id).map(ChatEntity::getChatId);
    }
}
