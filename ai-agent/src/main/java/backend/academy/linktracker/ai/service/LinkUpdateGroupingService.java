package backend.academy.linktracker.ai.service;

import backend.academy.linktracker.ai.configuration.AiAgentProperties;
import backend.academy.linktracker.ai.dto.Priority;
import backend.academy.linktracker.ai.dto.ProcessedLinkUpdate;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import java.util.concurrent.ScheduledFuture;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.TaskScheduler;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class LinkUpdateGroupingService {

    private final ProcessedLinkUpdateKafkaProducer producer;
    private final AiAgentProperties properties;
    private final TaskScheduler scheduler;

    private final ConcurrentMap<Long, UpdateGroup> activeGroups = new ConcurrentHashMap<>();

    public LinkUpdateGroupingService(
            ProcessedLinkUpdateKafkaProducer producer,
            AiAgentProperties properties,
            @Qualifier("groupingTaskScheduler") TaskScheduler scheduler) {
        this.producer = producer;
        this.properties = properties;
        this.scheduler = scheduler;
    }

    public void group(ProcessedLinkUpdate update) {
        for (Long chatId : update.tgChatIds()) {
            ProcessedLinkUpdate singleChatUpdate = new ProcessedLinkUpdate(
                    update.id(), update.url(), update.description(), List.of(chatId), update.priority());

            activeGroups.compute(chatId, (id, currentGroup) -> {
                if (currentGroup == null) {
                    List<ProcessedLinkUpdate> list = Collections.synchronizedList(new ArrayList<>());
                    list.add(singleChatUpdate);
                    long windowMs = properties.getGrouping().getWindowMs();
                    ScheduledFuture<?> future = scheduler.schedule(
                            () -> flushGroup(chatId), Instant.now().plusMillis(windowMs));
                    log.info("Started new grouping window for chat {} ({} ms)", chatId, windowMs);
                    return new UpdateGroup(list, future);
                } else {
                    currentGroup.updates().add(singleChatUpdate);
                    log.info("Added update to existing window for chat {}", chatId);
                    return currentGroup;
                }
            });
        }
    }

    private void flushGroup(long chatId) {
        UpdateGroup group = activeGroups.remove(chatId);
        if (group == null || group.updates().isEmpty()) {
            return;
        }

        List<ProcessedLinkUpdate> updates = group.updates();
        log.info("Flushing group for chat {} containing {} updates", chatId, updates.size());

        if (updates.size() == 1) {
            producer.send(updates.get(0));
        } else {
            ProcessedLinkUpdate merged = mergeUpdates(updates, chatId);
            producer.send(merged);
        }
    }

    private ProcessedLinkUpdate mergeUpdates(List<ProcessedLinkUpdate> updates, long chatId) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < updates.size(); i++) {
            sb.append(i + 1).append(". ").append(updates.get(i).description());
            if (i < updates.size() - 1) {
                sb.append("\n");
            }
        }

        Priority maxPriority = updates.stream()
                .map(ProcessedLinkUpdate::priority)
                .max(Comparator.comparingInt(Priority::weight))
                .orElse(Priority.MEDIUM);

        ProcessedLinkUpdate first = updates.get(0);
        return new ProcessedLinkUpdate(first.id(), first.url(), sb.toString(), List.of(chatId), maxPriority);
    }

    private record UpdateGroup(List<ProcessedLinkUpdate> updates, ScheduledFuture<?> future) {}
}
