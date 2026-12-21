package exception;

/**
 * Thrown when reading or writing serialized application data fails.
 */
public class StorageException extends BorrowBuddyException {
    private static final long serialVersionUID = 1L;

    public StorageException(String message, Throwable cause) {
        super(message, cause);
    }

    public StorageException(String message) {
        super(message);
    }
}
