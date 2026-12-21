package borrowbox.model;

/**
 * Lifecycle states of a listed item.
 */
public enum ItemStatus {
    AVAILABLE("Available"),
    BORROWED("Borrowed"),
    UNLISTED("Unlisted");

    private final String displayName;

    ItemStatus(String displayName) {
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
