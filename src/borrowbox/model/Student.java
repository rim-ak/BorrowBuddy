package borrowbox.model;

import borrowbox.contract.Rateable;
import borrowbox.exception.BusinessRuleException;
import borrowbox.exception.InsufficientBalanceException;
import borrowbox.exception.ValidationException;
import java.util.ArrayList;
import java.util.Locale;

/**
 * Student account capable of lending and borrowing items, holding a wallet with
 * escrow holds (available = balance - heldAmount, never negative), and receiving ratings.
 */
public class Student extends User implements Rateable {
    private static final long serialVersionUID = 1L;

    public static final int INITIAL_BALANCE = 0;
    public static final int MIN_DEPOSIT = 1;
    public static final int MAX_DEPOSIT = 100000;

    private final String phoneNumber;
    private int balance;
    private int heldAmount;
    private int totalEarned;
    private int totalSpent;
    private final ArrayList<Rating> ratings;

    public Student(String studentId, String name, String phoneNumber, String passwordHash)
            throws ValidationException {
        super(studentId, name, passwordHash);
        String cleanPhone = phoneNumber == null ? "" : phoneNumber.trim();
        if (!cleanPhone.matches("\\d{11}")) {
            throw new ValidationException("Phone number must be exactly 11 digits.");
        }
        this.phoneNumber = cleanPhone;
        this.balance = INITIAL_BALANCE;
        this.heldAmount = 0;
        this.totalEarned = 0;
        this.totalSpent = 0;
        this.ratings = new ArrayList<>();
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    @Override
    public String getRole() {
        return "Student";
    }

    /**
     * Centralized guarded conversion from User to Student (returns null for null or Admin).
     */
    public static Student fromUser(User user) {
        if (user != null && !user.isAdmin() && user instanceof Student) {
            return (Student) user;
        }
        return null;
    }

    /**
     * Validates core wallet invariants after deserialization or recovery.
     */
    public void validateInvariants() throws BusinessRuleException {
        if (balance < 0 || heldAmount < 0 || heldAmount > balance || totalEarned < 0 || totalSpent < 0) {
            throw new BusinessRuleException(
                    "Invalid wallet state for student '" + getUserId() + "'.");
        }
    }

    public int getBalance() {
        return balance;
    }

    public int getHeldAmount() {
        return heldAmount;
    }

    public int getAvailableBalance() {
        return balance - heldAmount;
    }

    public int getTotalEarned() {
        return totalEarned;
    }

    public int getTotalSpent() {
        return totalSpent;
    }

    /**
     * Adds funds from a demo top-up (whole numbers from Tk 1 to Tk 100000).
     */
    public void deposit(int amount) throws ValidationException {
        if (amount < MIN_DEPOSIT || amount > MAX_DEPOSIT) {
            throw new ValidationException(
                    "Top-up amount must be between Tk " + MIN_DEPOSIT + " and Tk " + MAX_DEPOSIT + ".");
        }
        if (amount > Integer.MAX_VALUE - this.balance) {
            throw new ValidationException("Top-up amount exceeds wallet limit.");
        }
        this.balance += amount;
    }

    /**
     * Deducts funds (platform fee, late fine, or unpaid due) from available balance only.
     * Never allows the balance or available balance to go negative.
     */
    public void payFromAvailable(int amount) throws ValidationException, InsufficientBalanceException {
        if (amount < 0) {
            throw new ValidationException("Payment amount cannot be negative.");
        }
        if (amount == 0) {
            return;
        }
        if (getAvailableBalance() < amount) {
            throw new InsufficientBalanceException(
                    "Insufficient available balance. Required: Tk " + amount
                            + ", Available: Tk " + getAvailableBalance()
                            + " (Wallet: Tk " + balance + ", Held: Tk " + heldAmount + ").");
        }
        this.balance -= amount;
        this.totalSpent += amount;
    }

    /**
     * Places funds on escrow hold inside the wallet so they cannot be spent elsewhere.
     */
    public void holdFunds(int amount) throws ValidationException, InsufficientBalanceException {
        if (amount < 0) {
            throw new ValidationException("Hold amount cannot be negative.");
        }
        if (amount == 0) {
            return;
        }
        if (getAvailableBalance() < amount) {
            throw new InsufficientBalanceException(
                    "Insufficient available balance. Required: Tk " + amount
                            + ", Available: Tk " + getAvailableBalance()
                            + " (Wallet: Tk " + balance + ", Held: Tk " + heldAmount + ").");
        }
        this.heldAmount += amount;
    }

    /**
     * Releases an escrow hold and transfers the settled amount out of the wallet.
     */
    public void releaseAndPayHeld(int amount) throws ValidationException, BusinessRuleException {
        if (amount < 0) {
            throw new ValidationException("Settlement amount cannot be negative.");
        }
        if (amount == 0) {
            return;
        }
        if (this.heldAmount < amount || this.balance < amount) {
            throw new BusinessRuleException("Held balance mismatch while settling transaction.");
        }
        this.heldAmount -= amount;
        this.balance -= amount;
        this.totalSpent += amount;
    }

    /**
     * Credits rent or late fine earnings to the owner's wallet.
     */
    public void receiveEarning(int amount) throws ValidationException {
        if (amount < 0) {
            throw new ValidationException("Earning amount cannot be negative.");
        }
        if (amount == 0) {
            return;
        }
        if (amount > Integer.MAX_VALUE - this.balance) {
            throw new ValidationException("Earning exceeds wallet limit.");
        }
        this.balance += amount;
        this.totalEarned += amount;
    }

    public void revertDeposit(int amount) {
        if (amount > 0 && getAvailableBalance() >= amount) {
            this.balance -= amount;
        }
    }

    public void revertPayment(int amount) {
        if (amount > 0 && this.totalSpent >= amount && amount <= Integer.MAX_VALUE - this.balance) {
            this.balance += amount;
            this.totalSpent -= amount;
        }
    }

    public void revertEarning(int amount) {
        if (amount > 0 && getAvailableBalance() >= amount && this.totalEarned >= amount) {
            this.balance -= amount;
            this.totalEarned -= amount;
        }
    }

    /**
     * Rebuilds this student's received ratings from the authoritative DataStore list.
     */
    public void rebuildRatings(ArrayList<Rating> synced) throws BusinessRuleException {
        ratings.clear();
        if (synced == null) {
            return;
        }
        for (Rating rating : synced) {
            if (rating != null && rating.getToStudentId().equals(getUserId())) {
                boolean duplicate = false;
                for (Rating existing : ratings) {
                    if (existing.getRequestId().equals(rating.getRequestId())
                            && existing.getFromStudentId().equals(rating.getFromStudentId())) {
                        duplicate = true;
                        break;
                    }
                }
                if (!duplicate) {
                    ratings.add(rating);
                }
            }
        }
    }

    /**
     * Removes a rating (used only when rolling back a failed save).
     */
    public void removeRating(Rating rating) {
        if (rating != null) {
            ratings.remove(rating);
        }
    }

    @Override
    public void addRating(Rating rating) throws BusinessRuleException {
        if (rating == null) {
            throw new BusinessRuleException("Rating cannot be null.");
        }
        if (!rating.getToStudentId().equals(getUserId())) {
            throw new BusinessRuleException("Rating target does not match this student.");
        }
        for (Rating existing : ratings) {
            if (existing.getRequestId().equals(rating.getRequestId())
                    && existing.getFromStudentId().equals(rating.getFromStudentId())) {
                throw new BusinessRuleException("You have already rated this transaction.");
            }
        }
        ratings.add(rating);
    }

    @Override
    public double getAverageRating() {
        if (ratings.isEmpty()) {
            return 0.0;
        }
        int sum = 0;
        for (Rating rating : ratings) {
            sum += rating.getStars();
        }
        return (double) sum / ratings.size();
    }

    @Override
    public int getRatingCount() {
        return ratings.size();
    }

    @Override
    public ArrayList<Rating> getRatings() {
        // Return a defensive copy so external callers cannot mutate internal state.
        return new ArrayList<>(ratings);
    }

    public String getFormattedRatingSummary() {
        if (ratings.isEmpty()) {
            return "No ratings";
        }
        return String.format(Locale.US, "%.1f ★ (%d)", getAverageRating(), ratings.size());
    }
}
