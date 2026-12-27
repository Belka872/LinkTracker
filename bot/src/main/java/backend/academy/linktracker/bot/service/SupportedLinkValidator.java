package backend.academy.linktracker.bot.service;

import java.net.URI;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

@Component
public class SupportedLinkValidator {

    private static final List<Pattern> SUPPORTED_LINK_PATTERNS = List.of(
            Pattern.compile("^https?://(www\\.)?github\\.com/[^/]+/[^/]+/?$", Pattern.CASE_INSENSITIVE),
            Pattern.compile("^https?://(www\\.)?stackoverflow\\.com/questions/\\d+(/.*)?$", Pattern.CASE_INSENSITIVE));

    public boolean supports(URI uri) {
        String normalizedUri = uri.toString();
        return SUPPORTED_LINK_PATTERNS.stream()
                .anyMatch(pattern -> pattern.matcher(normalizedUri).matches());
    }
}
