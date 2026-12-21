package borrowbox.data;

import borrowbox.exception.BusinessRuleException;
import borrowbox.exception.ValidationException;
import borrowbox.model.BorrowRequest;
import borrowbox.model.Item;
import borrowbox.model.Rating;
import borrowbox.model.Student;
import borrowbox.model.Transaction;
import borrowbox.model.User;
import java.io.Serializable;
import java.util.ArrayList;

/**
 * In-memory application state serialized to disk.
 * All collection fields are private and getters return defensive copies.
 */
public class DataStore implements Serializable {
    private static final long serialVersionUID = 1L;

    private final ArrayList<User> users;
    private final ArrayList<Item> items;
    private final ArrayList<BorrowRequest> requests;
    private final ArrayList<Rating> ratings;
    private final ArrayList<Transaction> transactions;

    private int nextItemNumber;
    private int nextRequestNumber;
    private int nextRatingNumber;
    private int nextTransactionNumber;
    private int nextDepositRefNumber;

    public DataStore() {
        this.users = new ArrayList<>();
        this.items = new ArrayList<>();
        this.requests = new ArrayList<>();
        this.ratings = new ArrayList<>();
        this.transactions = new ArrayList<>();
        this.nextItemNumber = 101;
        this.nextRequestNumber = 101;
        this.nextRatingNumber = 101;
        this.nextTransactionNumber = 101;
        this.nextDepositRefNumber = 1001;
    }

    public ArrayList<User> getUsers() {
        return new ArrayList<>(users);
    }

    public ArrayList<Student> getStudents() {
        ArrayList<Student> result = new ArrayList<>();
        for (User user : users) {
            Student student = Student.fromUser(user);
            if (student != null) {
                result.add(student);
            }
        }
        return result;
    }

    public ArrayList<Item> getItems() {
        return new ArrayList<>(items);
    }

    public ArrayList<BorrowRequest> getRequests() {
        return new ArrayList<>(requests);
    }

    public ArrayList<Rating> getRatings() {
        return new ArrayList<>(ratings);
    }

    public ArrayList<Transaction> getTransactions() {
        return new ArrayList<>(transactions);
    }

    public String nextItemId() {
        String id;
        do {
            id = "ITM-" + (nextItemNumber++);
        } while (findItemById(id) != null);
        return id;
    }

    public String nextRequestId() {
        String id;
        do {
            id = "REQ-" + (nextRequestNumber++);
        } while (findRequestById(id) != null);
        return id;
    }

    public String nextRatingId() {
        return "RAT-" + (nextRatingNumber++);
    }

    public String nextTransactionId() {
        return "TXN-" + (nextTransactionNumber++);
    }

    public String nextDepositReference() {
        return "DP-" + (nextDepositRefNumber++);
    }

    public User findUserById(String userId) {
        if (userId == null || userId.isBlank()) {
            return null;
        }
        String target = userId.trim();
        for (User user : users) {
            if (user.getUserId().equalsIgnoreCase(target)) {
                return user;
            }
        }
        return null;
    }

    public Student findStudentById(String studentId) {
        return Student.fromUser(findUserById(studentId));
    }

    public Item findItemById(String itemId) {
        if (itemId == null || itemId.isBlank()) {
            return null;
        }
        String target = itemId.trim();
        for (Item item : items) {
            if (item.getItemId().equalsIgnoreCase(target)) {
                return item;
            }
        }
        return null;
    }

    public BorrowRequest findRequestById(String requestId) {
        if (requestId == null || requestId.isBlank()) {
            return null;
        }
        String target = requestId.trim();
        for (BorrowRequest req : requests) {
            if (req.getRequestId().equalsIgnoreCase(target)) {
                return req;
            }
        }
        return null;
    }

    public void addUser(User user) throws ValidationException, BusinessRuleException {
        if (user == null) {
            throw new ValidationException("User cannot be null.");
        }
        if (findUserById(user.getUserId()) != null) {
            throw new BusinessRuleException("A user with ID '" + user.getUserId() + "' already exists.");
        }
        users.add(user);
    }

    public void addItem(Item item) throws ValidationException, BusinessRuleException {
        if (item == null) {
            throw new ValidationException("Item cannot be null.");
        }
        if (findItemById(item.getItemId()) != null) {
            throw new BusinessRuleException("Duplicate item ID: " + item.getItemId());
        }
        items.add(item);
    }

    public void addRequest(BorrowRequest request) throws ValidationException, BusinessRuleException {
        if (request == null) {
            throw new ValidationException("Borrow request cannot be null.");
        }
        if (findRequestById(request.getRequestId()) != null) {
            throw new BusinessRuleException("Duplicate request ID: " + request.getRequestId());
        }
        requests.add(request);
    }

    public void addRating(Rating rating) throws ValidationException, BusinessRuleException {
        if (rating == null) {
            throw new ValidationException("Rating cannot be null.");
        }
        for (Rating existing : ratings) {
            if (existing.getRequestId().equals(rating.getRequestId())
                    && existing.getFromStudentId().equals(rating.getFromStudentId())) {
                throw new BusinessRuleException("You have already rated this transaction.");
            }
        }
        ratings.add(rating);
    }

    /**
     * Removes a rating (used only when rolling back a failed save).
     */
    public void removeRating(Rating rating) {
        if (rating != null) {
            ratings.remove(rating);
        }
    }

    /**
     * Deduplicates DataStore ratings by (requestId, fromStudentId) and rebuilds
     * every Student's rating list from DataStore so the two lists stay identical.
     */
    public void syncStudentRatings() throws BusinessRuleException {
        ArrayList<Rating> unique = new ArrayList<>();
        for (Rating candidate : ratings) {
            if (candidate == null) {
                continue;
            }
            boolean duplicate = false;
            for (Rating seen : unique) {
                if (seen.getRequestId().equals(candidate.getRequestId())
                        && seen.getFromStudentId().equals(candidate.getFromStudentId())) {
                    duplicate = true;
                    break;
                }
            }
            if (!duplicate) {
                unique.add(candidate);
            }
        }
        ratings.clear();
        ratings.addAll(unique);

        for (Student student : getStudents()) {
            ArrayList<Rating> received = new ArrayList<>();
            for (Rating rating : ratings) {
                if (rating.getToStudentId().equals(student.getUserId())) {
                    received.add(rating);
                }
            }
            student.rebuildRatings(received);
        }
    }

    public void addTransaction(Transaction transaction) throws ValidationException {
        if (transaction == null) {
            throw new ValidationException("Transaction cannot be null.");
        }
        transactions.add(transaction);
    }

    public void removeItem(Item item) {
        if (item != null) {
            items.remove(item);
        }
    }

    public void removeTransaction(Transaction transaction) {
        if (transaction != null) {
            transactions.remove(transaction);
        }
    }
}
