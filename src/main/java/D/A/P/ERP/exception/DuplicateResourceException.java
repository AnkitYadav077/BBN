package D.A.P.ERP.exception;

public class DuplicateResourceException extends RuntimeException {

    public DuplicateResourceException(String resource, String field, Object value) {
        super("%s already exists with %s: %s".formatted(resource, field, value));
    }

    // a message of its own, e.g. for values repeated inside one bulk request
    public DuplicateResourceException(String message) {
        super(message);
    }
}
