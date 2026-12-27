package backend.academy.linktracker.scrapper;

import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.jdbc.core.JdbcTemplate;

final class TestDatabaseCleaner {
    private static final int MAX_ATTEMPTS = 5;

    private TestDatabaseCleaner() {}

    static synchronized void truncate(JdbcTemplate jdbcTemplate, String tables) {
        String sql = "TRUNCATE TABLE " + tables + " RESTART IDENTITY CASCADE";

        for (int attempt = 1; attempt <= MAX_ATTEMPTS; attempt++) {
            try {
                jdbcTemplate.execute(sql);
                return;
            } catch (PessimisticLockingFailureException e) {
                if (attempt == MAX_ATTEMPTS) {
                    throw e;
                }
                waitBeforeRetry(attempt);
            }
        }
    }

    private static void waitBeforeRetry(int attempt) {
        try {
            Thread.sleep(100L * attempt);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while waiting to retry database cleanup", e);
        }
    }
}
