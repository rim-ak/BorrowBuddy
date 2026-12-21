package exception;

/**
 * Base checked exception for all domain, validation, and storage errors in BorrowBuddy.
 */
public class BorrowBuddyException extends Exception {
    private static final long serialVersionUID = 1L;

    public BorrowBuddyException(String message) {
        super(message);
    }

    public BorrowBuddyException(String message, Throwable cause) {
        super(message, cause);
    }
}
