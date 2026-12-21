package borrowbox.exception;

/**
 * Thrown on failed login, duplicate registration, or unauthorized role actions.
 */
public class AuthenticationException extends BorrowBoxException {
    private static final long serialVersionUID = 1L;

    public AuthenticationException(String message) {
        super(message);
    }
}
