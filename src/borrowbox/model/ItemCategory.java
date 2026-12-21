package borrowbox.model;

/**
 * Supported campus item categories in BorrowBuddy.
 */
public enum ItemCategory {
    BOOK("Book", "Author"),
    CALCULATOR("Calculator", "Model"),
    LAB_EQUIPMENT("Lab Equipment", "Course Code"),
    DRAWING_TOOL("Drawing Tool", "Tool Type");

    private final String displayName;
    private final String extraFieldLabel;

    ItemCategory(String displayName, String extraFieldLabel) {
        this.displayName = displayName;
        this.extraFieldLabel = extraFieldLabel;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getExtraFieldLabel() {
        return extraFieldLabel;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
