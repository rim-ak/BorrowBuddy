package borrowbox.model;

import borrowbox.exception.BusinessRuleException;
import borrowbox.exception.ValidationException;
import java.io.Serializable;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;

/**
 * Tracks a borrow lifecycle from request submission through approval (rent held),
 * return (fine fixed without blocking), and owner/admin confirmation (rent, 10% fee,
 * and payable fine settled once; unpaid fine saved as due).
 */
public class BorrowRequest implements Serializable {
    private static final long serialVersionUID = 1L;
    public static final int STUCK_RETURN_DAYS = 2;

    private final String requestId;
    private final String itemId;
    private final String borrowerId;
    private final String ownerId;
    private final int requestedDays;
    private final int dailyRentSnapshot;
    private final int totalRent;
    private final LocalDate requestDate;
    private final String pickupSpot;
    private final String message;

    private LocalDate borrowDate;
    private LocalDate dueDate;
    private LocalDate returnRequestedDate;
    private LocalDate returnedDate;
    private int lateDays;
    private int lateFine;
    private int finePaid;
    private int dueRemaining;
    private int heldAmount;
    private boolean settled;
    private RequestStatus status;

    public BorrowRequest(
            String requestId,
            String itemId,
            String borrowerId,
            String ownerId,
            int requestedDays,
            int dailyRentSnapshot,
            LocalDate requestDate,
            String pickupSpot,
            String message) throws ValidationException {
        if (requestId == null || requestId.isBlank()) {
            throw new ValidationException("Request ID cannot be empty.");
        }
        if (itemId == null || itemId.isBlank()
                || borrowerId == null || borrowerId.isBlank()
                || ownerId == null || ownerId.isBlank()) {
            throw new ValidationException("Item, borrower, and owner IDs are required.");
        }
        if (borrowerId.equals(ownerId)) {
            throw new ValidationException("Borrower and owner cannot be the same student.");
        }
        if (requestedDays < 1) {
            throw new ValidationException("Borrow duration must be at least 1 day.");
        }
        if (dailyRentSnapshot < 0) {
            throw new ValidationException("Daily rent cannot be negative.");
        }
        if (requestDate == null) {
            throw new ValidationException("Request date is required.");
        }
        if (pickupSpot == null || pickupSpot.isBlank()) {
            throw new ValidationException("Pickup spot is required.");
        }
        long computedTotal = (long) requestedDays * dailyRentSnapshot;
        if (computedTotal > Integer.MAX_VALUE) {
            throw new ValidationException("Total rent exceeds supported limit.");
        }

        this.requestId = requestId.trim();
        this.itemId = itemId.trim();
        this.borrowerId = borrowerId.trim();
        this.ownerId = ownerId.trim();
        this.requestedDays = requestedDays;
        this.dailyRentSnapshot = dailyRentSnapshot;
        this.totalRent = (int) computedTotal;
        this.requestDate = requestDate;
        this.pickupSpot = pickupSpot.trim();
        this.message = message == null ? "" : message.trim();
        this.lateDays = 0;
        this.lateFine = 0;
        this.finePaid = 0;
        this.dueRemaining = 0;
        this.heldAmount = 0;
        this.settled = false;
        this.status = RequestStatus.PENDING;
    }

    public String getRequestId() {
        return requestId;
    }

    public String getItemId() {
        return itemId;
    }

    public String getBorrowerId() {
        return borrowerId;
    }

    public String getOwnerId() {
        return ownerId;
    }

    public int getRequestedDays() {
        return requestedDays;
    }

    public int getDailyRentSnapshot() {
        return dailyRentSnapshot;
    }

    public int getTotalRent() {
        return totalRent;
    }

    public LocalDate getRequestDate() {
        return requestDate;
    }

    public String getPickupSpot() {
        return pickupSpot;
    }

    public String getMessage() {
        return message;
    }

    public LocalDate getBorrowDate() {
        return borrowDate;
    }

    public LocalDate getDueDate() {
        return dueDate;
    }

    public LocalDate getReturnRequestedDate() {
        return returnRequestedDate;
    }

    public LocalDate getReturnedDate() {
        return returnedDate;
    }

    public int getLateDays() {
        return lateDays;
    }

    public int getLateFine() {
        return lateFine;
    }

    public int getFinePaid() {
        return finePaid;
    }

    public int getDueRemaining() {
        return dueRemaining;
    }

    public int getHeldAmount() {
        return heldAmount;
    }

    public boolean isSettled() {
        return settled;
    }

    public RequestStatus getStatus() {
        return status;
    }

    public void approve(LocalDate approvalDate) throws BusinessRuleException, ValidationException {
        if (this.status != RequestStatus.PENDING || this.settled) {
            throw new BusinessRuleException("Only pending unsettled requests can be approved.");
        }
        if (approvalDate == null) {
            throw new ValidationException("Approval date is required.");
        }
        this.borrowDate = approvalDate;
        this.dueDate = approvalDate.plusDays(requestedDays);
        this.heldAmount = this.totalRent;
        this.status = RequestStatus.BORROWED;
    }

    public void reject() throws BusinessRuleException {
        if (this.status != RequestStatus.PENDING) {
            throw new BusinessRuleException("Only pending requests can be rejected.");
        }
        this.status = RequestStatus.REJECTED;
    }

    public void cancel() throws BusinessRuleException {
        if (this.status != RequestStatus.PENDING) {
            throw new BusinessRuleException("Only pending requests can be cancelled.");
        }
        this.status = RequestStatus.CANCELLED;
    }

    /**
     * Marks return submitted and fixes late days and late fine as of the return date.
     * Rent remains held; late fine is NOT held here so returns are never blocked.
     */
    public void markReturnRequested(LocalDate returnDate, int fixedLateDays, int fixedLateFine)
            throws BusinessRuleException, ValidationException {
        if (this.status != RequestStatus.BORROWED || this.settled) {
            throw new BusinessRuleException("Only active unsettled loans can be marked for return.");
        }
        if (returnDate == null) {
            throw new ValidationException("Return date is required.");
        }
        if (fixedLateDays < 0 || fixedLateFine < 0) {
            throw new ValidationException("Late days and fine cannot be negative.");
        }
        this.returnRequestedDate = returnDate;
        this.lateDays = fixedLateDays;
        this.lateFine = fixedLateFine;
        this.heldAmount = this.totalRent;
        this.status = RequestStatus.RETURN_PENDING;
    }

    /**
     * Completes return, clears escrow hold exactly once, and records paid vs unpaid fine.
     */
    public void confirmReturn(LocalDate confirmedDate, int finePaidNow, int unpaidDue)
            throws BusinessRuleException, ValidationException {
        if (this.status != RequestStatus.RETURN_PENDING || this.settled) {
            throw new BusinessRuleException("This loan is not awaiting return confirmation or is already settled.");
        }
        if (confirmedDate == null) {
            throw new ValidationException("Confirmation date is required.");
        }
        if (finePaidNow < 0 || unpaidDue < 0 || finePaidNow + unpaidDue != this.lateFine) {
            throw new ValidationException("Fine payment breakdown must equal the fixed late fine.");
        }
        this.returnedDate = confirmedDate;
        this.finePaid = finePaidNow;
        this.dueRemaining = unpaidDue;
        this.heldAmount = 0;
        this.settled = true;
        this.status = RequestStatus.RETURNED;
    }

    /**
     * Applies a top-up payment toward this request's unpaid late-fine due.
     */
    public void payDue(int amount) throws ValidationException, BusinessRuleException {
        if (amount < 0) {
            throw new ValidationException("Due payment cannot be negative.");
        }
        if (amount > this.dueRemaining) {
            throw new BusinessRuleException("Due payment exceeds remaining due amount.");
        }
        this.dueRemaining -= amount;
        this.finePaid += amount;
    }

    public void revertDuePayment(int amount) {
        if (amount > 0 && this.finePaid >= amount) {
            this.dueRemaining += amount;
            this.finePaid -= amount;
        }
    }

    /**
     * Verifies monetary, hold, and settlement invariants on loaded requests.
     */
    public void validateInvariants() throws BusinessRuleException {
        if (requestedDays < 1 || dailyRentSnapshot < 0 || totalRent < 0
                || lateDays < 0 || lateFine < 0 || finePaid < 0
                || dueRemaining < 0 || heldAmount < 0) {
            throw new BusinessRuleException("Negative values found in request '" + requestId + "'.");
        }
        if (status == RequestStatus.RETURNED
                && (!settled || heldAmount != 0 || (long) finePaid + dueRemaining != lateFine)) {
            throw new BusinessRuleException("Invalid settlement invariants on request '" + requestId + "'.");
        }
    }

    /**
     * Phone numbers are shared only on approved, unfinished loans.
     */
    public boolean canSharePhone() {
        return status == RequestStatus.BORROWED || status == RequestStatus.RETURN_PENDING;
    }

    /**
     * True when return has been awaiting owner confirmation for at least 2 days.
     */
    public boolean isStuckReturn(LocalDate referenceDate) {
        if (status != RequestStatus.RETURN_PENDING || returnRequestedDate == null || referenceDate == null) {
            return false;
        }
        return !referenceDate.isBefore(returnRequestedDate.plusDays(STUCK_RETURN_DAYS));
    }

    /**
     * Returns true when a loan is currently past due (or was submitted for return past due).
     */
    public boolean isOverdueOn(LocalDate referenceDate) {
        if (dueDate == null || referenceDate == null) {
            return false;
        }
        if (status == RequestStatus.BORROWED) {
            return referenceDate.isAfter(dueDate);
        }
        if (status == RequestStatus.RETURN_PENDING && returnRequestedDate != null) {
            return returnRequestedDate.isAfter(dueDate);
        }
        return false;
    }

    /**
     * Counts late days from due date up to the fixed return click date (or reference date while still borrowed).
     */
    public int getRelevantLateDays(LocalDate referenceDate) {
        if (dueDate == null || referenceDate == null) {
            return 0;
        }
        if (status == RequestStatus.RETURNED || status == RequestStatus.RETURN_PENDING) {
            return lateDays;
        }
        if (status == RequestStatus.BORROWED) {
            long diff = ChronoUnit.DAYS.between(dueDate, referenceDate);
            return (int) Math.max(0, diff);
        }
        return 0;
    }
}
