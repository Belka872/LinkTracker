package backend.academy.linktracker.scrapper.service;

import backend.academy.linktracker.scrapper.exceptions.ChatNotFoundException;
import backend.academy.linktracker.scrapper.repository.table.ChatsTableRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ChatService {
    private final ChatsTableRepository chatsTableRepository;
    private final LinkService linkService;
    private final TagService tagService;

    @Transactional
    public void registerChat(long chatId) {
        if (!chatsTableRepository.existsByChatId(chatId)) {
            chatsTableRepository.insert(chatId);
        }
    }

    @Transactional
    public void deleteChat(long chatId) {
        if (!chatsTableRepository.existsByChatId(chatId)) {
            throw new ChatNotFoundException("Chat not found: " + chatId);
        }
        long chatDbId = chatsTableRepository
                .findIdByChatId(chatId)
                .orElseThrow(() -> new IllegalStateException("Chat record is missing: " + chatId));
        linkService.removeAllByChat(chatDbId);
        tagService.removeAllByChat(chatId);
        chatsTableRepository.deleteByChatId(chatId);
    }

    @Transactional(readOnly = true)
    public boolean exists(long chatId) {
        return chatsTableRepository.existsByChatId(chatId);
    }
}
