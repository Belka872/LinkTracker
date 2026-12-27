package backend.academy.linktracker.scrapper.metrics;

import java.net.URI;
import java.util.Locale;

public final class TrackedSourceClassifier {
    private TrackedSourceClassifier() {}

    public static String classify(URI uri) {
        if (uri == null || uri.getHost() == null) {
            return "other";
        }
        String host = uri.getHost().toLowerCase(Locale.ROOT);
        if (host.equals("github.com") || host.endsWith(".github.com")) {
            return "github";
        }
        if (host.equals("stackoverflow.com") || host.endsWith(".stackoverflow.com")) {
            return "stackoverflow";
        }
        return "other";
    }
}
