package exception;

/**
 * Thrown when a student's wallet balance is negative or cannot cover the requested rent.
 */
public class InsufficientBalanceException extends BorrowBuddyException {
    private static final long serialVersionUID = 1L;

    public InsufficientBalanceException(String message) {
        super(message);
    }
}
