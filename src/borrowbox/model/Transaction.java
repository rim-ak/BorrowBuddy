package borrowbox.model;

import borrowbox.exception.ValidationException;
import java.io.Serializable;
import java.time.LocalDate;

/**
 * Immutable wallet ledger entry tracking top-ups, 10% platform fees, rent, fines, and dues.
 */
public class Transaction implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String transactionId;
    private final String userId;
    private final TransactionType type;
    private final int amount;
    private final LocalDate date;
    private final String description;
    private final String reference;

    public Transaction(
            String transactionId,
            String userId,
            TransactionType type,
            int amount,
            LocalDate date,
            String description,
            String reference) throws ValidationException {
        if (transactionId == null || transactionId.isBlank()) {
            throw new ValidationException("Transaction ID cannot be empty.");
        }
        if (userId == null || userId.isBlank()) {
            throw new ValidationException("User ID is required for a transaction.");
        }
        if (type == null) {
            throw new ValidationException("Transaction type is required.");
        }
        if (date == null) {
            throw new ValidationException("Transaction date is required.");
        }
        if (description == null || description.isBlank()) {
            throw new ValidationException("Transaction description cannot be empty.");
        }
        if (reference == null || reference.isBlank()) {
            throw new ValidationException("Transaction reference cannot be empty.");
        }
        this.transactionId = transactionId.trim();
        this.userId = userId.trim();
        this.type = type;
        this.amount = amount;
        this.date = date;
        this.description = description.trim();
        this.reference = reference.trim();
    }

    public String getTransactionId() {
        return transactionId;
    }

    public String getUserId() {
        return userId;
    }

    public TransactionType getType() {
        return type;
    }

    public int getAmount() {
        return amount;
    }

    public LocalDate getDate() {
        return date;
    }

    public String getDescription() {
        return description;
    }

    public String getReference() {
        return reference;
    }
}
