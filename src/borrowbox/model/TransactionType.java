package borrowbox.model;

/**
 * Wallet ledger entry types in BorrowBuddy.
 * Only PLATFORM_FEE counts toward BorrowBuddy platform income.
 */
public enum TransactionType {
    DEPOSIT("DEPOSIT"),
    PLATFORM_FEE("PLATFORM_FEE"),
    RENT_PAID("RENT_PAID"),
    RENT_RECEIVED("RENT_RECEIVED"),
    FINE_PAID("FINE_PAID"),
    FINE_RECEIVED("FINE_RECEIVED");

    private final String codeLabel;

    TransactionType(String codeLabel) {
        this.codeLabel = codeLabel;
    }

    public String getDisplayName() {
        return codeLabel;
    }

    @Override
    public String toString() {
        return codeLabel;
    }
}
