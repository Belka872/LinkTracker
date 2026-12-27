package backend.academy.linktracker.scrapper.exceptions;

public class InvalidLinkException extends RuntimeException {
    public InvalidLinkException(String message) {
        super(message);
    }
}
