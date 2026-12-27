package backend.academy.linktracker.scrapper.exceptions;

public class RateLimitExceededException extends RuntimeException {
    public RateLimitExceededException(String clientIp) {
        super("Rate limit exceeded for IP " + clientIp);
    }
}
