package backend.academy.linktracker.ai.dto;

import java.util.Locale;

public enum Priority {
    LOW(1),
    MEDIUM(2),
    HIGH(3);

    private final int weight;

    Priority(int weight) {
        this.weight = weight;
    }

    public int weight() {
        return weight;
    }

    public static Priority parse(String value) {
        return Priority.valueOf(value.toUpperCase(Locale.ROOT));
    }
}
