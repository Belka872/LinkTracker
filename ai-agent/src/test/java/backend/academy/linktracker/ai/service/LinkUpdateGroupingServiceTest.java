package backend.academy.linktracker.ai.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import backend.academy.linktracker.ai.configuration.AiAgentProperties;
import backend.academy.linktracker.ai.dto.Priority;
import backend.academy.linktracker.ai.dto.ProcessedLinkUpdate;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.ScheduledFuture;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.scheduling.TaskScheduler;

class LinkUpdateGroupingServiceTest {

    private LinkUpdateGroupingService groupingService;
    private ProcessedLinkUpdateKafkaProducer producer;
    private TaskScheduler scheduler;
    private AiAgentProperties properties;

    @BeforeEach
    void setUp() {
        producer = mock(ProcessedLinkUpdateKafkaProducer.class);
        scheduler = mock(TaskScheduler.class);
        ScheduledFuture<?> scheduledFuture = mock(ScheduledFuture.class);
        doReturn(scheduledFuture).when(scheduler).schedule(any(Runnable.class), any(Instant.class));
        properties = new AiAgentProperties();
        properties.getGrouping().setWindowMs(200); // 200ms window for fast tests
        groupingService = new LinkUpdateGroupingService(producer, properties, scheduler);
    }

    @Test
    void shouldSendImmediatelySingleUpdateIfWindowExpires() {
        ProcessedLinkUpdate update =
                new ProcessedLinkUpdate(1L, "https://example.com/1", "Update 1", List.of(111L), Priority.MEDIUM);

        groupingService.group(update);

        // Verification that it's NOT sent immediately
        verify(producer, never()).send(any());

        flushScheduledTasks(1);

        ArgumentCaptor<ProcessedLinkUpdate> captor = ArgumentCaptor.forClass(ProcessedLinkUpdate.class);
        verify(producer).send(captor.capture());

        ProcessedLinkUpdate sent = captor.getValue();
        assertThat(sent.id()).isEqualTo(1L);
        assertThat(sent.url()).isEqualTo("https://example.com/1");
        assertThat(sent.description()).isEqualTo("Update 1");
        assertThat(sent.tgChatIds()).containsExactly(111L);
        assertThat(sent.priority()).isEqualTo(Priority.MEDIUM);
    }

    @Test
    void shouldGroupMultipleUpdatesForSameChatAndCalculateMaxPriority() {
        ProcessedLinkUpdate update1 =
                new ProcessedLinkUpdate(1L, "https://example.com/1", "Description A", List.of(111L), Priority.LOW);
        ProcessedLinkUpdate update2 =
                new ProcessedLinkUpdate(2L, "https://example.com/2", "Description B", List.of(111L), Priority.HIGH);
        ProcessedLinkUpdate update3 =
                new ProcessedLinkUpdate(3L, "https://example.com/3", "Description C", List.of(111L), Priority.MEDIUM);

        groupingService.group(update1);
        groupingService.group(update2);
        groupingService.group(update3);

        flushScheduledTasks(1);

        ArgumentCaptor<ProcessedLinkUpdate> captor = ArgumentCaptor.forClass(ProcessedLinkUpdate.class);
        verify(producer).send(captor.capture());

        ProcessedLinkUpdate sent = captor.getValue();
        assertThat(sent.id()).isEqualTo(1L); // Takes details from the first update
        assertThat(sent.url()).isEqualTo("https://example.com/1");
        assertThat(sent.tgChatIds()).containsExactly(111L);
        assertThat(sent.priority()).isEqualTo(Priority.HIGH); // Max of LOW, HIGH, MEDIUM
        assertThat(sent.description()).isEqualTo("1. Description A\n2. Description B\n3. Description C");
    }

    @Test
    void shouldNotMixUpdatesForDifferentChats() {
        ProcessedLinkUpdate update1 =
                new ProcessedLinkUpdate(1L, "https://example.com/1", "For chat 1", List.of(111L), Priority.MEDIUM);
        ProcessedLinkUpdate update2 =
                new ProcessedLinkUpdate(2L, "https://example.com/2", "For chat 2", List.of(222L), Priority.LOW);

        groupingService.group(update1);
        groupingService.group(update2);

        flushScheduledTasks(2);

        ArgumentCaptor<ProcessedLinkUpdate> captor = ArgumentCaptor.forClass(ProcessedLinkUpdate.class);
        verify(producer, times(2)).send(captor.capture());
        List<ProcessedLinkUpdate> sentList = captor.getAllValues();

        assertThat(sentList).hasSize(2);
        assertThat(sentList.stream().map(ProcessedLinkUpdate::tgChatIds).flatMap(List::stream))
                .containsExactlyInAnyOrder(111L, 222L);
    }

    @Test
    void shouldSplitMultichatUpdateAndGroupSeparately() {
        ProcessedLinkUpdate multichatUpdate = new ProcessedLinkUpdate(
                1L, "https://example.com/1", "Shared Update", List.of(111L, 222L), Priority.MEDIUM);
        ProcessedLinkUpdate updateForChat2 = new ProcessedLinkUpdate(
                2L, "https://example.com/2", "Only Chat 2 Update", List.of(222L), Priority.HIGH);

        groupingService.group(multichatUpdate);
        groupingService.group(updateForChat2);

        flushScheduledTasks(2);

        ArgumentCaptor<ProcessedLinkUpdate> captor = ArgumentCaptor.forClass(ProcessedLinkUpdate.class);
        verify(producer, times(2)).send(captor.capture());
        List<ProcessedLinkUpdate> sentList = captor.getAllValues();

        ProcessedLinkUpdate forChat1 = sentList.stream()
                .filter(u -> u.tgChatIds().contains(111L))
                .findFirst()
                .orElseThrow();

        ProcessedLinkUpdate forChat2 = sentList.stream()
                .filter(u -> u.tgChatIds().contains(222L))
                .findFirst()
                .orElseThrow();

        // Chat 1 has only one update -> not grouped
        assertThat(forChat1.description()).isEqualTo("Shared Update");
        assertThat(forChat1.priority()).isEqualTo(Priority.MEDIUM);

        // Chat 2 has two updates -> grouped
        assertThat(forChat2.description()).isEqualTo("1. Shared Update\n2. Only Chat 2 Update");
        assertThat(forChat2.priority()).isEqualTo(Priority.HIGH); // Max of MEDIUM and HIGH
    }

    private void flushScheduledTasks(int expectedTasks) {
        ArgumentCaptor<Runnable> captor = ArgumentCaptor.forClass(Runnable.class);
        verify(scheduler, times(expectedTasks)).schedule(captor.capture(), any(Instant.class));
        captor.getAllValues().forEach(Runnable::run);
    }
}
