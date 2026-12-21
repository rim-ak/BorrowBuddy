package borrowbox.model;

/**
 * Lifecycle states for a borrow request:
 * PENDING -> BORROWED -> RETURN_PENDING -> RETURNED, or REJECTED / CANCELLED.
 */
public enum RequestStatus {
    PENDING("Pending"),
    BORROWED("Borrowed"),
    RETURN_PENDING("Return Pending"),
    RETURNED("Returned"),
    REJECTED("Rejected"),
    CANCELLED("Cancelled");

    private final String displayName;

    RequestStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
