package borrowbox.model;

import borrowbox.exception.ValidationException;

/**
 * Drawing tool listing with tool type metadata and a Tk 10/day late fee.
 */
public class DrawingTool extends Item {
    private static final long serialVersionUID = 1L;
    public static final int LATE_FEE_PER_DAY = 10;

    private String toolType;

    public DrawingTool(
            String itemId,
            String name,
            String description,
            ItemCondition condition,
            int dailyRent,
            int maxBorrowDays,
            String ownerId,
            String toolType) throws ValidationException {
        super(itemId, name, description, condition, dailyRent, maxBorrowDays, ownerId);
        setExtraFieldValue(toolType);
    }

    public String getToolType() {
        return toolType;
    }

    @Override
    public ItemCategory getCategory() {
        return ItemCategory.DRAWING_TOOL;
    }

    @Override
    public int getLateFeePerDay() {
        return LATE_FEE_PER_DAY;
    }

    @Override
    public String getExtraDetails() {
        return "Tool Type: " + toolType;
    }

    @Override
    public String getExtraFieldLabel() {
        return "Tool Type";
    }

    @Override
    public String getExtraFieldValue() {
        return toolType;
    }

    @Override
    public final void setExtraFieldValue(String value) throws ValidationException {
        if (value == null || value.isBlank()) {
            throw new ValidationException("Tool type cannot be empty for a Drawing Tool.");
        }
        this.toolType = value.trim();
    }
}
