package borrowbox.service;

import borrowbox.data.DataStore;
import borrowbox.data.FileStorage;
import borrowbox.exception.AuthenticationException;
import borrowbox.exception.BorrowBoxException;
import borrowbox.exception.BusinessRuleException;
import borrowbox.exception.InsufficientBalanceException;
import borrowbox.exception.ValidationException;
import borrowbox.model.BorrowRequest;
import borrowbox.model.Item;
import borrowbox.model.ItemStatus;
import borrowbox.model.RequestStatus;
import borrowbox.model.Student;
import borrowbox.model.Transaction;
import borrowbox.model.TransactionType;
import borrowbox.model.User;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;

/**
 * Enforces borrow request (with pickup spot, optional message, and unpaid-due blocking),
 * approval (rent escrow hold), unblocked return submission, owner or 2-day stuck-return admin
 * confirmation (10% PLATFORM_FEE on rent, partial fine payout with unpaid due), and phone privacy.
 */
public class BorrowService {
    public static final int PLATFORM_FEE_PERCENT = 10;

    private final DataStore store;
    private final FileStorage storage;

    public BorrowService(DataStore store, FileStorage storage) {
        this.store = store;
        this.storage = storage;
    }

    /**
     * Submits a borrow request dated today (see overloaded method for validation rules).
     */
    public BorrowRequest requestBorrow(
            User actor, String itemId, int requestedDays, String pickupSpot, String message)
            throws BorrowBoxException {
        return requestBorrow(actor, itemId, requestedDays, pickupSpot, message, LocalDate.now());
    }

    /**
     * Submits a borrow request. Deducts nothing, requires a pickup spot, blocks borrowers
     * with any unpaid due, and requires available balance >= total rent for paid items.
     */
    public BorrowRequest requestBorrow(
            User actor,
            String itemId,
            int requestedDays,
            String pickupSpot,
            String message,
            LocalDate requestDate) throws BorrowBoxException {
        Student borrower = requireStudent(actor, "Only students can request to borrow items.");
        Item item = requireItem(itemId);

        if (item.getStatus() != ItemStatus.AVAILABLE) {
            throw new BusinessRuleException("This item is currently not available for borrowing.");
        }
        if (item.getOwnerId().equals(borrower.getUserId())) {
            throw new BusinessRuleException("You cannot borrow your own item.");
        }
        int unpaidDue = getTotalUnpaidDue(borrower.getUserId());
        if (unpaidDue > 0) {
            throw new BusinessRuleException(
                    "You have an unpaid late-fine due of Tk " + unpaidDue
                            + ". Please top up your wallet to clear dues before requesting another item.");
        }
        if (requestedDays < 1 || requestedDays > item.getMaxBorrowDays()) {
            throw new ValidationException(
                    "Borrow duration must be between 1 and " + item.getMaxBorrowDays() + " days.");
        }
        if (pickupSpot == null || pickupSpot.isBlank()) {
            throw new ValidationException("Pickup spot is required.");
        }
        for (BorrowRequest existing : store.getRequests()) {
            if (existing.getItemId().equals(item.getItemId())
                    && existing.getBorrowerId().equals(borrower.getUserId())
                    && existing.getStatus() == RequestStatus.PENDING) {
                throw new BusinessRuleException("You already have a pending request for this item.");
            }
        }

        long totalRentLong = (long) requestedDays * item.getDailyRent();
        if (totalRentLong > Integer.MAX_VALUE) {
            throw new ValidationException("Total rent exceeds supported limit.");
        }
        int totalRent = (int) totalRentLong;

        if (totalRent > 0 && borrower.getAvailableBalance() < totalRent) {
            throw new InsufficientBalanceException(
                    "Insufficient available balance to request this item. Required rent: Tk " + totalRent
                            + ", Available: Tk " + borrower.getAvailableBalance()
                            + " (Held: Tk " + borrower.getHeldAmount() + ").");
        }

        BorrowRequest request = new BorrowRequest(
                store.nextRequestId(),
                item.getItemId(),
                borrower.getUserId(),
                item.getOwnerId(),
                requestedDays,
                item.getDailyRent(),
                requestDate,
                pickupSpot,
                message);
        store.addRequest(request);
        storage.save(store);
        return request;
    }

    /**
     * Cancels a pending outgoing request (borrower only).
     */
    public void cancelRequest(User actor, String requestId) throws BorrowBoxException {
        Student borrower = requireStudent(actor, "Only students can cancel borrow requests.");
        BorrowRequest request = requireRequest(requestId);
        if (!request.getBorrowerId().equals(borrower.getUserId())) {
            throw new AuthenticationException("You can only cancel your own outgoing requests.");
        }
        request.cancel();
        storage.save(store);
    }

    /**
     * Rejects a pending incoming request (owner only).
     */
    public void rejectRequest(User actor, String requestId) throws BorrowBoxException {
        Student owner = requireStudent(actor, "Only item owners can reject borrow requests.");
        BorrowRequest request = requireRequest(requestId);
        if (!request.getOwnerId().equals(owner.getUserId())) {
            throw new AuthenticationException("You can only reject requests for items you own.");
        }
        request.reject();
        storage.save(store);
    }

    /**
     * Approves a pending request as of today.
     */
    public void approveRequest(User actor, String requestId) throws BorrowBoxException {
        approveRequest(actor, requestId, LocalDate.now());
    }

    /**
     * Approves a pending request: re-checks borrower available balance, holds the rent
     * inside the borrower's wallet, sets dates, marks item borrowed, and rejects competing requests.
     */
    public void approveRequest(User actor, String requestId, LocalDate approvalDate) throws BorrowBoxException {
        Student owner = requireStudent(actor, "Only item owners can approve borrow requests.");
        BorrowRequest request = requireRequest(requestId);
        if (!request.getOwnerId().equals(owner.getUserId())) {
            throw new AuthenticationException("You can only approve requests for items you own.");
        }
        if (request.getStatus() != RequestStatus.PENDING) {
            throw new BusinessRuleException("Only pending requests can be approved.");
        }

        Item item = requireItem(request.getItemId());
        if (item.getStatus() != ItemStatus.AVAILABLE) {
            throw new BusinessRuleException("Cannot approve because this item is no longer available.");
        }
        Student borrower = requireRegisteredStudent(request.getBorrowerId());
        int unpaidDue = getTotalUnpaidDue(borrower.getUserId());
        if (unpaidDue > 0) {
            throw new BusinessRuleException(
                    "Cannot approve because the borrower has an unpaid late-fine due of Tk " + unpaidDue + ".");
        }

        int rent = request.getTotalRent();
        if (rent > 0) {
            // Re-check available funds before holding rent in escrow.
            borrower.holdFunds(rent);
        }

        request.approve(approvalDate);
        item.markBorrowed();

        // Automatically reject all competing pending requests for the same item.
        for (BorrowRequest other : store.getRequests()) {
            if (!other.getRequestId().equals(request.getRequestId())
                    && other.getItemId().equals(item.getItemId())
                    && other.getStatus() == RequestStatus.PENDING) {
                other.reject();
            }
        }

        storage.save(store);
    }

    /**
     * Borrower marks an active loan as returned as of today (never blocked on balance).
     */
    public void markReturned(User actor, String requestId) throws BorrowBoxException {
        markReturned(actor, requestId, LocalDate.now());
    }

    /**
     * Borrower initiates return: fixes late days and late fine as of returnDate without
     * blocking on balance or holding the fine.
     */
    public void markReturned(User actor, String requestId, LocalDate returnDate) throws BorrowBoxException {
        Student borrower = requireStudent(actor, "Only students can mark borrowed items as returned.");
        BorrowRequest request = requireRequest(requestId);
        if (!request.getBorrowerId().equals(borrower.getUserId())) {
            throw new AuthenticationException("You can only return items that you borrowed.");
        }
        if (request.getStatus() != RequestStatus.BORROWED) {
            throw new BusinessRuleException("Only active borrowed loans can be marked for return.");
        }

        Item item = requireItem(request.getItemId());
        long rawLateDays = ChronoUnit.DAYS.between(request.getDueDate(), returnDate);
        int lateDays = (int) Math.max(0, rawLateDays);
        long fineLong = (long) lateDays * item.getLateFeePerDay();
        int lateFine = (int) Math.min(Integer.MAX_VALUE, fineLong);

        request.markReturnRequested(returnDate, lateDays, lateFine);
        storage.save(store);
    }

    /**
     * Confirms a return as of today (owner anytime, or Admin after 2 days pending).
     */
    public void confirmReturn(User actor, String requestId) throws BorrowBoxException {
        confirmReturn(actor, requestId, LocalDate.now());
    }

    /**
     * Confirms a return (owner anytime, or Admin after 2 days pending): releases held rent,
     * deducts 10% PLATFORM_FEE (rounded down) from owner's rent earnings, pays as much of
     * the late fine as borrower's available balance covers, and stores any shortfall as due.
     */
    public void confirmReturn(User actor, String requestId, LocalDate confirmedDate) throws BorrowBoxException {
        if (actor == null) {
            throw new AuthenticationException("Please log in first.");
        }
        BorrowRequest request = requireRequest(requestId);
        if (request.getStatus() != RequestStatus.RETURN_PENDING || request.isSettled()) {
            throw new BusinessRuleException("This loan is not awaiting return confirmation or was already confirmed.");
        }

        boolean confirmedByAdmin = actor.isAdmin();
        if (confirmedByAdmin) {
            if (!request.isStuckReturn(confirmedDate)) {
                throw new BusinessRuleException(
                        "Admin can confirm a return only after it has been pending for at least "
                                + BorrowRequest.STUCK_RETURN_DAYS + " days.");
            }
        } else if (Student.fromUser(actor) == null || !request.getOwnerId().equals(actor.getUserId())) {
            throw new AuthenticationException("Only the item's owner can confirm a return.");
        }

        Item item = requireItem(request.getItemId());
        Student borrower = requireRegisteredStudent(request.getBorrowerId());
        Student owner = requireRegisteredStudent(request.getOwnerId());

        int rent = request.getTotalRent();
        int platformFee = rent / PLATFORM_FEE_PERCENT;
        int lateFine = request.getLateFine();
        String adminSuffix = confirmedByAdmin ? " [Admin confirmed]" : "";

        if (rent > 0) {
            borrower.releaseAndPayHeld(rent);
            owner.receiveEarning(rent);

            String rentRef = "RENT-" + request.getRequestId();
            store.addTransaction(new Transaction(
                    store.nextTransactionId(),
                    borrower.getUserId(),
                    TransactionType.RENT_PAID,
                    -rent,
                    confirmedDate,
                    "Rent paid for " + item.getName() + " (" + request.getRequestId() + ")" + adminSuffix,
                    rentRef));
            store.addTransaction(new Transaction(
                    store.nextTransactionId(),
                    owner.getUserId(),
                    TransactionType.RENT_RECEIVED,
                    rent,
                    confirmedDate,
                    "Rent received for " + item.getName() + " (" + request.getRequestId() + ")" + adminSuffix,
                    rentRef));

            if (platformFee > 0) {
                owner.payFromAvailable(platformFee);
                store.addTransaction(new Transaction(
                        store.nextTransactionId(),
                        owner.getUserId(),
                        TransactionType.PLATFORM_FEE,
                        -platformFee,
                        confirmedDate,
                        "10% platform fee on rent for " + item.getName() + " (" + request.getRequestId() + ")" + adminSuffix,
                        "FEE-" + request.getRequestId()));
            }
        }

        int finePaidNow = Math.min(lateFine, borrower.getAvailableBalance());
        int unpaidDue = lateFine - finePaidNow;
        if (finePaidNow > 0) {
            borrower.payFromAvailable(finePaidNow);
            owner.receiveEarning(finePaidNow);

            String fineRef = "FINE-" + request.getRequestId();
            store.addTransaction(new Transaction(
                    store.nextTransactionId(),
                    borrower.getUserId(),
                    TransactionType.FINE_PAID,
                    -finePaidNow,
                    confirmedDate,
                    "Late fine (" + request.getLateDays() + " day(s)) paid for " + item.getName() + adminSuffix,
                    fineRef));
            store.addTransaction(new Transaction(
                    store.nextTransactionId(),
                    owner.getUserId(),
                    TransactionType.FINE_RECEIVED,
                    finePaidNow,
                    confirmedDate,
                    "Late fine (" + request.getLateDays() + " day(s)) received for " + item.getName() + adminSuffix,
                    fineRef));
        }

        request.confirmReturn(confirmedDate, finePaidNow, unpaidDue);
        item.markReturned();
        if (rent - platformFee > 0 || finePaidNow > 0) {
            WalletService.settleUnpaidDues(store, owner, confirmedDate);
        }
        storage.save(store);
    }

    /**
     * Sums all remaining unpaid late-fine dues owed by the given student.
     */
    public int getTotalUnpaidDue(String studentId) {
        if (studentId == null) {
            return 0;
        }
        int total = 0;
        for (BorrowRequest req : store.getRequests()) {
            if (req.getBorrowerId().equals(studentId) && req.getDueRemaining() > 0) {
                total += req.getDueRemaining();
            }
        }
        return total;
    }

    /**
     * Returns the counterparty's phone number ONLY to the borrower or owner
     * of an approved, unfinished loan (BORROWED or RETURN_PENDING).
     */
    public String getCounterpartyPhone(User viewer, BorrowRequest request) {
        if (viewer == null || viewer.isAdmin() || request == null || !request.canSharePhone()) {
            return "";
        }
        String viewerId = viewer.getUserId();
        String otherId;
        if (viewerId.equals(request.getBorrowerId())) {
            otherId = request.getOwnerId();
        } else if (viewerId.equals(request.getOwnerId())) {
            otherId = request.getBorrowerId();
        } else {
            return "";
        }
        Student other = store.findStudentById(otherId);
        return other == null ? "" : other.getPhoneNumber();
    }

    /**
     * Estimates the current (or fixed, if returned/pending) late fine using polymorphic item rates.
     */
    public int estimateCurrentFine(BorrowRequest request, LocalDate referenceDate) {
        if (request == null) {
            return 0;
        }
        if (request.getStatus() == RequestStatus.RETURNED || request.getStatus() == RequestStatus.RETURN_PENDING) {
            return request.getLateFine();
        }
        Item item = store.findItemById(request.getItemId());
        if (item == null) {
            return 0;
        }
        int lateDays = request.getRelevantLateDays(referenceDate);
        return lateDays * item.getLateFeePerDay();
    }

    /**
     * Returns incoming requests for an owner (newest first).
     */
    public ArrayList<BorrowRequest> getIncomingRequests(String ownerId) {
        ArrayList<BorrowRequest> result = new ArrayList<>();
        if (ownerId == null) {
            return result;
        }
        ArrayList<BorrowRequest> all = store.getRequests();
        for (int i = all.size() - 1; i >= 0; i--) {
            BorrowRequest req = all.get(i);
            if (req.getOwnerId().equals(ownerId)) {
                result.add(req);
            }
        }
        return result;
    }

    /**
     * Returns outgoing requests for a borrower (newest first).
     */
    public ArrayList<BorrowRequest> getOutgoingRequests(String borrowerId) {
        ArrayList<BorrowRequest> result = new ArrayList<>();
        if (borrowerId == null) {
            return result;
        }
        ArrayList<BorrowRequest> all = store.getRequests();
        for (int i = all.size() - 1; i >= 0; i--) {
            BorrowRequest req = all.get(i);
            if (req.getBorrowerId().equals(borrowerId)) {
                result.add(req);
            }
        }
        return result;
    }

    /**
     * Returns a student's borrowed loan history (newest first).
     */
    public ArrayList<BorrowRequest> getBorrowedHistory(String borrowerId) {
        return getOutgoingRequests(borrowerId);
    }

    /**
     * Returns a student's lent loan history (newest first).
     */
    public ArrayList<BorrowRequest> getLentHistory(String ownerId) {
        return getIncomingRequests(ownerId);
    }

    /**
     * Returns all campus borrow requests (newest first).
     */
    public ArrayList<BorrowRequest> getAllRequests() {
        ArrayList<BorrowRequest> all = store.getRequests();
        ArrayList<BorrowRequest> reversed = new ArrayList<>(all.size());
        for (int i = all.size() - 1; i >= 0; i--) {
            reversed.add(all.get(i));
        }
        return reversed;
    }

    /**
     * Finds a borrow request by ID, or returns null.
     */
    public BorrowRequest findRequestById(String requestId) {
        return store.findRequestById(requestId);
    }

    private Student requireStudent(User actor, String errorMessage) throws AuthenticationException {
        Student student = Student.fromUser(actor);
        if (student == null) {
            throw new AuthenticationException(errorMessage);
        }
        return student;
    }

    private Student requireRegisteredStudent(String studentId) throws BusinessRuleException {
        Student student = store.findStudentById(studentId);
        if (student == null) {
            throw new BusinessRuleException("Student account '" + studentId + "' not found.");
        }
        return student;
    }

    private Item requireItem(String itemId) throws BusinessRuleException {
        Item item = store.findItemById(itemId);
        if (item == null) {
            throw new BusinessRuleException("Item '" + itemId + "' not found.");
        }
        return item;
    }

    private BorrowRequest requireRequest(String requestId) throws BusinessRuleException {
        BorrowRequest req = store.findRequestById(requestId);
        if (req == null) {
            throw new BusinessRuleException("Borrow request '" + requestId + "' not found.");
        }
        return req;
    }
}
