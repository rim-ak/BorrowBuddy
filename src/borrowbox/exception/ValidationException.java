package borrowbox.exception;

/**
 * Thrown when user input fails field validation (empty values, invalid numbers, out-of-range days).
 */
public class ValidationException extends BorrowBoxException {
    private static final long serialVersionUID = 1L;

    public ValidationException(String message) {
        super(message);
    }
}
