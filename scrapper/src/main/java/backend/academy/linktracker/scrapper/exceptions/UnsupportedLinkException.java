package backend.academy.linktracker.scrapper.exceptions;

public class UnsupportedLinkException extends RuntimeException {
    public UnsupportedLinkException(String message) {
        super(message);
    }
}
