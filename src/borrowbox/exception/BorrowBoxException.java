package borrowbox.exception;

/**
 * Base checked exception for all domain, validation, and storage errors in BorrowBox.
 */
public class BorrowBoxException extends Exception {
    private static final long serialVersionUID = 1L;

    public BorrowBoxException(String message) {
        super(message);
    }

    public BorrowBoxException(String message, Throwable cause) {
        super(message, cause);
    }
}
