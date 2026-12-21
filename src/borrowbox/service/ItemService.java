package borrowbox.service;

import borrowbox.data.DataStore;
import borrowbox.data.FileStorage;
import borrowbox.exception.AuthenticationException;
import borrowbox.exception.BorrowBoxException;
import borrowbox.exception.BusinessRuleException;
import borrowbox.exception.StorageException;
import borrowbox.exception.ValidationException;
import borrowbox.model.Book;
import borrowbox.model.BorrowRequest;
import borrowbox.model.Calculator;
import borrowbox.model.DrawingTool;
import borrowbox.model.Item;
import borrowbox.model.ItemCategory;
import borrowbox.model.ItemCondition;
import borrowbox.model.ItemStatus;
import borrowbox.model.LabEquipment;
import borrowbox.model.RequestStatus;
import borrowbox.model.Student;
import borrowbox.model.User;
import java.util.ArrayList;

/**
 * Manages free campus item listings, edits, unlisting, relisting, and overloaded search operations.
 */
public class ItemService {
    private final DataStore store;
    private final FileStorage storage;

    public ItemService(DataStore store, FileStorage storage) {
        this.store = store;
        this.storage = storage;
    }

    /**
     * Creates and saves a new item listing for free.
     */
    public Item addItem(
            User actor,
            String name,
            ItemCategory category,
            String description,
            ItemCondition condition,
            int dailyRent,
            int maxBorrowDays,
            String categorySpecificValue) throws BorrowBoxException {
        Student owner = Student.fromUser(actor);
        if (owner == null) {
            throw new AuthenticationException("Only students can list items for lending.");
        }
        if (category == null) {
            throw new ValidationException("Item category is required.");
        }

        String itemId = store.nextItemId();
        Item created = createItemForCategory(
                itemId, name, category, description, condition, dailyRent, maxBorrowDays, owner.getUserId(), categorySpecificValue);

        store.addItem(created);
        try {
            storage.save(store);
        } catch (StorageException ex) {
            store.removeItem(created);
            throw ex;
        }
        return created;
    }

    /**
     * Edits an existing non-borrowed item for free.
     */
    public void updateItem(
            User actor,
            String itemId,
            String name,
            String description,
            ItemCondition condition,
            int dailyRent,
            int maxBorrowDays,
            String categorySpecificValue) throws BorrowBoxException {
        if (actor == null || actor.isAdmin()) {
            throw new AuthenticationException("Only the item owner can edit a listing.");
        }
        Item item = requireItem(itemId);
        if (!item.getOwnerId().equals(actor.getUserId())) {
            throw new AuthenticationException("You can only edit items that you own.");
        }
        item.updateDetails(name, description, condition, dailyRent, maxBorrowDays, categorySpecificValue);
        storage.save(store);
    }

    /**
     * Unlists an item not currently on loan and rejects pending requests.
     */
    public void unlistItem(User actor, String itemId) throws BorrowBoxException {
        if (actor == null) {
            throw new AuthenticationException("Please log in first.");
        }
        Item item = requireItem(itemId);
        if (!actor.isAdmin() && !item.getOwnerId().equals(actor.getUserId())) {
            throw new AuthenticationException("You do not have permission to unlist this item.");
        }
        item.unlist();
        for (BorrowRequest req : store.getRequests()) {
            if (req.getItemId().equals(item.getItemId()) && req.getStatus() == RequestStatus.PENDING) {
                req.reject();
            }
        }
        storage.save(store);
    }

    /**
     * Relists an unlisted item so it is available again.
     */
    public void relistItem(User actor, String itemId) throws BorrowBoxException {
        if (actor == null || actor.isAdmin()) {
            throw new AuthenticationException("Only the item owner can relist an item.");
        }
        Item item = requireItem(itemId);
        if (!item.getOwnerId().equals(actor.getUserId())) {
            throw new AuthenticationException("You can only relist items that you own.");
        }
        item.relist();
        storage.save(store);
    }

    /**
     * Overloaded search: filters active campus listings by item name only.
     */
    public ArrayList<Item> search(String query) {
        return search(query, null, false);
    }

    /**
     * Overloaded search: filters active campus listings by category only.
     */
    public ArrayList<Item> search(ItemCategory category) {
        return search("", category, false);
    }

    /**
     * Overloaded search: filters active campus listings by name, category, and availability.
     */
    public ArrayList<Item> search(String query, ItemCategory category, boolean availableOnly) {
        ArrayList<Item> matches = new ArrayList<>();
        for (Item item : store.getItems()) {
            if (item.getStatus() == ItemStatus.UNLISTED) {
                continue;
            }
            if (availableOnly && item.getStatus() != ItemStatus.AVAILABLE) {
                continue;
            }
            if (category != null && item.getCategory() != category) {
                continue;
            }
            if (!item.matchesQuery(query)) {
                continue;
            }
            matches.add(item);
        }
        return matches;
    }

    /**
     * Returns a copy of all items owned by the given student ID.
     */
    public ArrayList<Item> getItemsByOwner(String ownerId) {
        ArrayList<Item> result = new ArrayList<>();
        if (ownerId == null) {
            return result;
        }
        for (Item item : store.getItems()) {
            if (item.getOwnerId().equals(ownerId)) {
                result.add(item);
            }
        }
        return result;
    }

    /**
     * Returns a defensive copy of all campus items.
     */
    public ArrayList<Item> getAllItems() {
        return store.getItems();
    }

    /**
     * Finds an item by ID, or returns null.
     */
    public Item findItemById(String itemId) {
        return store.findItemById(itemId);
    }

    private Item requireItem(String itemId) throws BusinessRuleException {
        Item item = store.findItemById(itemId);
        if (item == null) {
            throw new BusinessRuleException("Item '" + itemId + "' was not found.");
        }
        return item;
    }

    private static Item createItemForCategory(
            String itemId,
            String name,
            ItemCategory category,
            String description,
            ItemCondition condition,
            int dailyRent,
            int maxBorrowDays,
            String ownerId,
            String extraValue) throws ValidationException {
        switch (category) {
            case BOOK:
                return new Book(itemId, name, description, condition, dailyRent, maxBorrowDays, ownerId, extraValue);
            case CALCULATOR:
                return new Calculator(itemId, name, description, condition, dailyRent, maxBorrowDays, ownerId, extraValue);
            case LAB_EQUIPMENT:
                return new LabEquipment(itemId, name, description, condition, dailyRent, maxBorrowDays, ownerId, extraValue);
            case DRAWING_TOOL:
                return new DrawingTool(itemId, name, description, condition, dailyRent, maxBorrowDays, ownerId, extraValue);
            default:
                throw new ValidationException("Unsupported item category: " + category);
        }
    }
}
