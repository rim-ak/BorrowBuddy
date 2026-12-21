package borrowbox.model;

import borrowbox.contract.Searchable;
import borrowbox.exception.BusinessRuleException;
import borrowbox.exception.ValidationException;
import java.io.Serializable;
import java.util.Locale;

/**
 * Abstract base class for lendable campus items. Subclasses supply category-specific
 * metadata and polymorphic late-fee schedules.
 */
public abstract class Item implements Serializable, Searchable {
    private static final long serialVersionUID = 1L;

    private final String itemId;
    private String name;
    private String description;
    private ItemCondition condition;
    private int dailyRent;
    private int maxBorrowDays;
    private final String ownerId;
    private ItemStatus status;

    protected Item(
            String itemId,
            String name,
            String description,
            ItemCondition condition,
            int dailyRent,
            int maxBorrowDays,
            String ownerId) throws ValidationException {
        validateCoreFields(itemId, name, description, condition, dailyRent, maxBorrowDays, ownerId);
        this.itemId = itemId.trim();
        this.name = name.trim();
        this.description = description.trim();
        this.condition = condition;
        this.dailyRent = dailyRent;
        this.maxBorrowDays = maxBorrowDays;
        this.ownerId = ownerId.trim();
        this.status = ItemStatus.AVAILABLE;
    }

    private static void validateCoreFields(
            String itemId,
            String name,
            String description,
            ItemCondition condition,
            int dailyRent,
            int maxBorrowDays,
            String ownerId) throws ValidationException {
        if (itemId == null || itemId.isBlank()) {
            throw new ValidationException("Item ID cannot be empty.");
        }
        if (name == null || name.isBlank()) {
            throw new ValidationException("Item name cannot be empty.");
        }
        if (description == null || description.isBlank()) {
            throw new ValidationException("Item description cannot be empty.");
        }
        if (condition == null) {
            throw new ValidationException("Item condition is required.");
        }
        if (dailyRent < 0) {
            throw new ValidationException("Daily rent cannot be negative.");
        }
        if (maxBorrowDays < 1) {
            throw new ValidationException("Maximum borrow days must be at least 1.");
        }
        if (ownerId == null || ownerId.isBlank()) {
            throw new ValidationException("Owner ID cannot be empty.");
        }
    }

    public String getItemId() {
        return itemId;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public ItemCondition getCondition() {
        return condition;
    }

    public int getDailyRent() {
        return dailyRent;
    }

    public int getMaxBorrowDays() {
        return maxBorrowDays;
    }

    public String getOwnerId() {
        return ownerId;
    }

    public ItemStatus getStatus() {
        return status;
    }

    public boolean isFree() {
        return dailyRent == 0;
    }

    public abstract ItemCategory getCategory();

    public abstract int getLateFeePerDay();

    public abstract String getExtraDetails();

    public abstract String getExtraFieldLabel();

    public abstract String getExtraFieldValue();

    public abstract void setExtraFieldValue(String value) throws ValidationException;

    /**
     * Updates item details only when the item is not currently borrowed.
     */
    public void updateDetails(
            String newName,
            String newDescription,
            ItemCondition newCondition,
            int newDailyRent,
            int newMaxBorrowDays,
            String newExtraFieldValue) throws ValidationException, BusinessRuleException {
        if (this.status == ItemStatus.BORROWED) {
            throw new BusinessRuleException("Cannot edit an item while it is currently on loan.");
        }
        validateCoreFields(this.itemId, newName, newDescription, newCondition, newDailyRent, newMaxBorrowDays, this.ownerId);
        // Validate category-specific value first so invalid input leaves state untouched.
        setExtraFieldValue(newExtraFieldValue);
        this.name = newName.trim();
        this.description = newDescription.trim();
        this.condition = newCondition;
        this.dailyRent = newDailyRent;
        this.maxBorrowDays = newMaxBorrowDays;
    }

    public void markBorrowed() throws BusinessRuleException {
        if (this.status != ItemStatus.AVAILABLE) {
            throw new BusinessRuleException("Only available items can be borrowed.");
        }
        this.status = ItemStatus.BORROWED;
    }

    public void markReturned() throws BusinessRuleException {
        if (this.status != ItemStatus.BORROWED) {
            throw new BusinessRuleException("Only borrowed items can be marked returned.");
        }
        this.status = ItemStatus.AVAILABLE;
    }

    public void unlist() throws BusinessRuleException {
        if (this.status == ItemStatus.BORROWED) {
            throw new BusinessRuleException("Cannot unlist an item while it is currently on loan.");
        }
        if (this.status == ItemStatus.UNLISTED) {
            throw new BusinessRuleException("This item is already unlisted.");
        }
        this.status = ItemStatus.UNLISTED;
    }

    public void relist() throws BusinessRuleException {
        if (this.status != ItemStatus.UNLISTED) {
            throw new BusinessRuleException("Only unlisted items can be relisted.");
        }
        this.status = ItemStatus.AVAILABLE;
    }

    @Override
    public boolean matchesQuery(String query) {
        if (query == null || query.isBlank()) {
            return true;
        }
        String normalized = query.trim().toLowerCase(Locale.ROOT);
        return name.toLowerCase(Locale.ROOT).contains(normalized);
    }
}
