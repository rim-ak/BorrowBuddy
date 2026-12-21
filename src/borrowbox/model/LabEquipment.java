package borrowbox.model;

import borrowbox.exception.ValidationException;

/**
 * Lab equipment listing with course code metadata and a Tk 50/day late fee.
 */
public class LabEquipment extends Item {
    private static final long serialVersionUID = 1L;
    public static final int LATE_FEE_PER_DAY = 50;

    private String courseCode;

    public LabEquipment(
            String itemId,
            String name,
            String description,
            ItemCondition condition,
            int dailyRent,
            int maxBorrowDays,
            String ownerId,
            String courseCode) throws ValidationException {
        super(itemId, name, description, condition, dailyRent, maxBorrowDays, ownerId);
        setExtraFieldValue(courseCode);
    }

    public String getCourseCode() {
        return courseCode;
    }

    @Override
    public ItemCategory getCategory() {
        return ItemCategory.LAB_EQUIPMENT;
    }

    @Override
    public int getLateFeePerDay() {
        return LATE_FEE_PER_DAY;
    }

    @Override
    public String getExtraDetails() {
        return "Course Code: " + courseCode;
    }

    @Override
    public String getExtraFieldLabel() {
        return "Course Code";
    }

    @Override
    public String getExtraFieldValue() {
        return courseCode;
    }

    @Override
    public final void setExtraFieldValue(String value) throws ValidationException {
        if (value == null || value.isBlank()) {
            throw new ValidationException("Course code cannot be empty for Lab Equipment.");
        }
        this.courseCode = value.trim();
    }
}
