package borrowbox.model;

import borrowbox.exception.ValidationException;

/**
 * Calculator listing with model metadata and a Tk 20/day late fee.
 */
public class Calculator extends Item {
    private static final long serialVersionUID = 1L;
    public static final int LATE_FEE_PER_DAY = 20;

    private String model;

    public Calculator(
            String itemId,
            String name,
            String description,
            ItemCondition condition,
            int dailyRent,
            int maxBorrowDays,
            String ownerId,
            String model) throws ValidationException {
        super(itemId, name, description, condition, dailyRent, maxBorrowDays, ownerId);
        setExtraFieldValue(model);
    }

    public String getModel() {
        return model;
    }

    @Override
    public ItemCategory getCategory() {
        return ItemCategory.CALCULATOR;
    }

    @Override
    public int getLateFeePerDay() {
        return LATE_FEE_PER_DAY;
    }

    @Override
    public String getExtraDetails() {
        return "Model: " + model;
    }

    @Override
    public String getExtraFieldLabel() {
        return "Model";
    }

    @Override
    public String getExtraFieldValue() {
        return model;
    }

    @Override
    public final void setExtraFieldValue(String value) throws ValidationException {
        if (value == null || value.isBlank()) {
            throw new ValidationException("Model cannot be empty for a Calculator.");
        }
        this.model = value.trim();
    }
}
