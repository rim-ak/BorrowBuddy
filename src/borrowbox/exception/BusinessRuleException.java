package borrowbox.exception;

/**
 * Thrown when an operation violates a domain rule (borrowing own item, invalid transition, rating twice).
 */
public class BusinessRuleException extends BorrowBoxException {
    private static final long serialVersionUID = 1L;

    public BusinessRuleException(String message) {
        super(message);
    }
}
