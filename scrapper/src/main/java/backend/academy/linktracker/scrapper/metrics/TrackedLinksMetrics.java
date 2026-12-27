package backend.academy.linktracker.scrapper.metrics;

import backend.academy.linktracker.scrapper.repository.table.LinksTableRepository;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.MultiGauge;
import io.micrometer.core.instrument.Tags;
import jakarta.annotation.PostConstruct;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
public class TrackedLinksMetrics {
    private final LinksTableRepository linksTableRepository;
    private final MultiGauge linksGauge;

    public TrackedLinksMetrics(LinksTableRepository linksTableRepository, MeterRegistry registry) {
        this.linksTableRepository = linksTableRepository;
        this.linksGauge = MultiGauge.builder("links_on_track_total")
                .description("Number of active tracked links by source")
                .register(registry);
    }

    @PostConstruct
    void initialize() {
        refresh();
    }

    @Scheduled(fixedDelayString = "${app.metrics.links-refresh-delay-ms:30000}")
    void refresh() {
        Map<String, Long> counts = new LinkedHashMap<>();
        counts.put("github", 0L);
        counts.put("stackoverflow", 0L);
        counts.put("other", 0L);
        counts.putAll(linksTableRepository.findAll().stream()
                .collect(Collectors.groupingBy(
                        link -> TrackedSourceClassifier.classify(link.url()), Collectors.counting())));

        linksGauge.register(
                counts.entrySet().stream()
                        .map(entry -> MultiGauge.Row.of(Tags.of("tracked_source", entry.getKey()), entry.getValue()))
                        .toList(),
                true);
    }
}
