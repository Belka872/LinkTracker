package backend.academy.linktracker.scrapper.metrics;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import org.junit.jupiter.api.Test;

class TrackedSourceClassifierTest {

    @Test
    void shouldClassifySupportedSources() {
        assertThat(TrackedSourceClassifier.classify(URI.create("https://github.com/user/repo")))
                .isEqualTo("github");
        assertThat(TrackedSourceClassifier.classify(URI.create("https://stackoverflow.com/questions/1/title")))
                .isEqualTo("stackoverflow");
    }

    @Test
    void shouldClassifyUnknownSourceAsOther() {
        assertThat(TrackedSourceClassifier.classify(URI.create("https://example.com/page")))
                .isEqualTo("other");
    }
}
