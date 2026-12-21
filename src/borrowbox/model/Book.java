package borrowbox.model;

import borrowbox.exception.ValidationException;

/**
 * Book listing with author metadata and a Tk 5/day late fee.
 */
public class Book extends Item {
    private static final long serialVersionUID = 1L;
    public static final int LATE_FEE_PER_DAY = 5;

    private String author;

    public Book(
            String itemId,
            String name,
            String description,
            ItemCondition condition,
            int dailyRent,
            int maxBorrowDays,
            String ownerId,
            String author) throws ValidationException {
        super(itemId, name, description, condition, dailyRent, maxBorrowDays, ownerId);
        setExtraFieldValue(author);
    }

    public String getAuthor() {
        return author;
    }

    @Override
    public ItemCategory getCategory() {
        return ItemCategory.BOOK;
    }

    @Override
    public int getLateFeePerDay() {
        return LATE_FEE_PER_DAY;
    }

    @Override
    public String getExtraDetails() {
        return "Author: " + author;
    }

    @Override
    public String getExtraFieldLabel() {
        return "Author";
    }

    @Override
    public String getExtraFieldValue() {
        return author;
    }

    @Override
    public final void setExtraFieldValue(String value) throws ValidationException {
        if (value == null || value.isBlank()) {
            throw new ValidationException("Author cannot be empty for a Book.");
        }
        this.author = value.trim();
    }
}
