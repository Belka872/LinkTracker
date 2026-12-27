package backend.academy.linktracker.ai.configuration;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@ConfigurationProperties(prefix = "app.ai-agent")
@Validated
@Getter
@Setter
public class AiAgentProperties {

    @Valid
    private FilteringProperties filtering = new FilteringProperties();

    @Valid
    private SummarizationProperties summarization = new SummarizationProperties();

    @Valid
    private OpenAiProperties openai = new OpenAiProperties();

    @Valid
    private PrioritizationProperties prioritization = new PrioritizationProperties();

    @Valid
    private GroupingProperties grouping = new GroupingProperties();

    @Getter
    @Setter
    public static class PrioritizationProperties {
        private List<String> highKeywords = new ArrayList<>();
        private List<String> lowKeywords = new ArrayList<>();
    }

    @Getter
    @Setter
    public static class GroupingProperties {
        @Min(0)
        private long windowMs = 30000;
    }

    @Getter
    @Setter
    public static class FilteringProperties {

        private List<String> stopWords = new ArrayList<>();

        private List<String> excludedAuthors = new ArrayList<>();

        @Min(0)
        private int minLength = 20;
    }

    @Getter
    @Setter
    public static class SummarizationProperties {

        @NotNull
        private SummarizationMode mode = SummarizationMode.OPENAI;

        @Min(0)
        private int threshold = 500;

        private boolean fallbackToStub = true;
    }

    @Getter
    @Setter
    public static class OpenAiProperties {

        private String apiKey = "";

        private String baseUrl = "";

        private String project = "";

        @NotBlank
        private String model = "gpt-5.5";

        @NotNull
        private Duration timeout = Duration.ofSeconds(10);

        @Min(1)
        private int maxOutputWords = 80;
    }

    public enum SummarizationMode {
        OPENAI,
        STUB
    }
}
