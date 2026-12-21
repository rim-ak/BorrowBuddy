package borrowbox.test;

import borrowbox.data.DataStore;
import borrowbox.data.FileStorage;
import borrowbox.data.SampleData;
import borrowbox.exception.AuthenticationException;
import borrowbox.exception.BorrowBoxException;
import borrowbox.exception.BusinessRuleException;
import borrowbox.exception.InsufficientBalanceException;
import borrowbox.exception.ValidationException;
import borrowbox.model.Admin;
import borrowbox.model.BorrowRequest;
import borrowbox.model.Item;
import borrowbox.model.ItemCategory;
import borrowbox.model.ItemCondition;
import borrowbox.model.ItemStatus;
import borrowbox.model.RequestStatus;
import borrowbox.model.Student;
import borrowbox.model.TransactionType;
import borrowbox.model.User;
import borrowbox.service.AuthService;
import borrowbox.service.BorrowService;
import borrowbox.service.ItemService;
import borrowbox.service.RatingService;
import borrowbox.service.WalletService;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

/**
 * Standalone verification runner covering free posting, 10% PLATFORM_FEE, simple top-up,
 * unblocked returns with unpaid dues (oldest-first auto-pay), phone/pickup rules,
 * stuck return admin confirmation, authorization, ratings, and serialization.
 */
public class ServiceCheck {
    private int passed = 0;
    private int failed = 0;

    public static void main(String[] args) {
        ServiceCheck runner = new ServiceCheck();
        runner.runAll();
        System.out.println("--------------------------------------------------");
        System.out.println("Summary: " + runner.passed + " passed, " + runner.failed + " failed");
        if (runner.failed > 0) {
            System.exit(1);
        }
    }

    private void runAll() {
        checkFreePostingAtZeroBalance();
        checkSimpleTopUpBoundsAndDeposit();
        checkEscrowTenPercentFeeAndDoubleConfirm();
        checkPlatformIncomeOnlyCountsPlatformFee();
        checkStuckReturnAdminConfirmRules();
        checkHeldMoneyBlockedForSecondLoan();
        checkReturnNeverBlockedAndSavesUnpaidDue();
        checkUnpaidDueBlocksRequestAndApproval();
        checkTopUpAutoPaysDuesOldestFirst();
        checkIncomingRentOrFineAutoPaysDuesOldestFirst();
        checkLateFinesForAllCategories();
        checkEasyMeetingAndPhoneVisibility();
        checkBorrowOwnItemAndApproveRejectsOthers();
        checkRatingTwiceBlocked();
        checkDataSurvivesSaveAndReload();
        checkSampleDataBalancesAndRules();
    }

    private void checkFreePostingAtZeroBalance() {
        String name = "free posting allows listing at Tk 0 with no fee transaction";
        try {
            DataStore store = new DataStore();
            FileStorage storage = FileStorage.inMemoryOnly();
            AuthService auth = new AuthService(store, storage);
            ItemService items = new ItemService(store, storage);

            Student student = auth.registerStudent("Poster", "P1", "01711111111", "pass123");
            assertTrue(student.getBalance() == 0, "New student must start with Tk 0");
            Item item = items.addItem(
                    student, "Free Post Book", ItemCategory.BOOK, "Clean",
                    ItemCondition.GOOD, 25, 5, "Author A");
            assertTrue(item.getStatus() == ItemStatus.AVAILABLE, "Item should be AVAILABLE");
            assertTrue(student.getBalance() == 0, "Posting must not charge a fee");
            assertTrue(store.getTransactions().isEmpty(), "Posting must not create any fee transaction");
            pass(name);
        } catch (Throwable t) {
            fail(name, t.getMessage());
        }
    }

    private void checkSimpleTopUpBoundsAndDeposit() {
        String name = "simple top up accepts 1..100000, records DEPOSIT, and rejects out-of-range";
        try {
            DataStore store = new DataStore();
            FileStorage storage = FileStorage.inMemoryOnly();
            AuthService auth = new AuthService(store, storage);
            WalletService wallets = new WalletService(store, storage);

            Student student = auth.registerStudent("Topper", "T1", "01711111112", "pass123");
            boolean lowRejected = false;
            try {
                wallets.topUp(student, 0);
            } catch (ValidationException expected) {
                lowRejected = true;
            }
            boolean highRejected = false;
            try {
                wallets.topUp(student, 100001);
            } catch (ValidationException expected) {
                highRejected = true;
            }
            assertTrue(lowRejected && highRejected, "0 and 100001 must be rejected");
            assertTrue(student.getBalance() == 0 && store.getTransactions().isEmpty(), "Rejected top-ups add nothing");

            WalletService.TopUpResult r1 = wallets.topUp(student, 1);
            WalletService.TopUpResult r2 = wallets.topUp(student, 100000);
            assertTrue(student.getBalance() == 100001, "Expected Tk 100001 total balance");
            assertTrue(r1.getDepositTransaction().getType() == TransactionType.DEPOSIT, "Must record DEPOSIT");
            assertTrue(!r1.getDepositTransaction().getReference().equals(r2.getDepositTransaction().getReference()),
                    "Deposit references must be unique");
            assertTrue(wallets.getTotalPlatformIncome() == 0, "Deposits must never count as platform income");
            pass(name);
        } catch (Throwable t) {
            fail(name, t.getMessage());
        }
    }

    private void checkEscrowTenPercentFeeAndDoubleConfirm() {
        String name = "request, approve, return and confirm: 10% fee rounded down and pays once";
        try {
            DataStore store = new DataStore();
            FileStorage storage = FileStorage.inMemoryOnly();
            AuthService auth = new AuthService(store, storage);
            WalletService wallets = new WalletService(store, storage);
            ItemService items = new ItemService(store, storage);
            BorrowService borrows = new BorrowService(store, storage);

            Student owner = auth.registerStudent("Owner", "U1", "01711111101", "pass123");
            Student borrower = auth.registerStudent("Borrower", "U2", "01711111102", "pass123");
            wallets.topUp(borrower, 200);

            // Daily rent 19 * 3 days = 57 -> 10% floor = Tk 5 -> net to owner = Tk 52
            Item book = items.addItem(
                    owner, "Java Book", ItemCategory.BOOK, "Clean",
                    ItemCondition.GOOD, 19, 5, "Cay Horstmann");

            LocalDate day0 = LocalDate.now();
            BorrowRequest req = borrows.requestBorrow(borrower, book.getItemId(), 3, "Library Gate", "Thanks!", day0);
            assertTrue(borrower.getBalance() == 200 && borrower.getHeldAmount() == 0,
                    "Request must not deduct or hold funds");

            borrows.approveRequest(owner, req.getRequestId(), day0);
            assertTrue(borrower.getBalance() == 200 && borrower.getHeldAmount() == 57
                    && borrower.getAvailableBalance() == 143, "Rent Tk 57 must be held on approval");
            assertTrue(owner.getBalance() == 0, "Owner must not receive rent before confirmation");

            borrows.markReturned(borrower, req.getRequestId(), day0.plusDays(2));
            assertTrue(owner.getBalance() == 0, "Owner must not receive rent until confirmed");

            borrows.confirmReturn(owner, req.getRequestId(), day0.plusDays(2));
            assertTrue(borrower.getHeldAmount() == 0 && borrower.getBalance() == 143, "Borrower pays Tk 57 once");
            assertTrue(owner.getBalance() == 52, "Owner receives 57 - 5 = Tk 52 (10% fee rounded down)");
            assertTrue(wallets.getTotalPlatformIncome() == 5, "Platform fee must be Tk 5");
            assertTrue(book.getStatus() == ItemStatus.AVAILABLE, "Item must become available again");

            // Double confirm blocked and pays nothing twice
            boolean secondBlocked = false;
            try {
                borrows.confirmReturn(owner, req.getRequestId(), day0.plusDays(2));
            } catch (BusinessRuleException expected) {
                secondBlocked = true;
            }
            assertTrue(secondBlocked, "Double confirm must be blocked");
            assertTrue(owner.getBalance() == 52 && wallets.getTotalPlatformIncome() == 5,
                    "Double confirm must not move money twice");
            pass(name);
        } catch (Throwable t) {
            fail(name, t.getMessage());
        }
    }

    private void checkPlatformIncomeOnlyCountsPlatformFee() {
        String name = "platform income counts only PLATFORM_FEE (zero on free items and late fines)";
        try {
            DataStore store = new DataStore();
            FileStorage storage = FileStorage.inMemoryOnly();
            AuthService auth = new AuthService(store, storage);
            WalletService wallets = new WalletService(store, storage);
            ItemService items = new ItemService(store, storage);
            BorrowService borrows = new BorrowService(store, storage);

            Student owner = auth.registerStudent("Owner", "PF1", "01711111201", "pass123");
            Student borrower = auth.registerStudent("Borrower", "PF2", "01711111202", "pass123");
            wallets.topUp(borrower, 200);

            Item freeLab = items.addItem(
                    owner, "Free Kit", ItemCategory.LAB_EQUIPMENT, "Lab",
                    ItemCondition.NEW, 0, 2, "EEE-101"); // fine 50/day, rent 0
            Item cheapBook = items.addItem(
                    owner, "Cheap Book", ItemCategory.BOOK, "Book",
                    ItemCondition.GOOD, 9, 1, "Author"); // rent 9 -> 10% floor = 0
            Item paidCalc = items.addItem(
                    owner, "Calc", ItemCategory.CALCULATOR, "Sci",
                    ItemCondition.GOOD, 25, 4, "fx-991"); // 2 days = 50 -> fee 5

            LocalDate start = LocalDate.of(2026, 2, 1);
            // 1. Free item returned 2 days late -> Tk 100 fine, Tk 0 platform fee
            BorrowRequest r1 = borrows.requestBorrow(borrower, freeLab.getItemId(), 2, "Gate", "", start);
            borrows.approveRequest(owner, r1.getRequestId(), start);
            borrows.markReturned(borrower, r1.getRequestId(), start.plusDays(4));
            borrows.confirmReturn(owner, r1.getRequestId(), start.plusDays(4));
            assertTrue(wallets.getTotalPlatformIncome() == 0, "No platform fee on free items or late fines");

            // 2. Rent Tk 9 -> 10% floor is Tk 0
            BorrowRequest r2 = borrows.requestBorrow(borrower, cheapBook.getItemId(), 1, "Gate", "", start);
            borrows.approveRequest(owner, r2.getRequestId(), start);
            borrows.markReturned(borrower, r2.getRequestId(), start.plusDays(1));
            borrows.confirmReturn(owner, r2.getRequestId(), start.plusDays(1));
            assertTrue(wallets.getTotalPlatformIncome() == 0, "Rent Tk 9 rounds 10% down to Tk 0");

            // 3. Rent Tk 50 returned 1 day late (fine Tk 20) -> fee strictly on rent = Tk 5
            BorrowRequest r3 = borrows.requestBorrow(borrower, paidCalc.getItemId(), 2, "Gate", "", start);
            borrows.approveRequest(owner, r3.getRequestId(), start);
            borrows.markReturned(borrower, r3.getRequestId(), start.plusDays(3));
            borrows.confirmReturn(owner, r3.getRequestId(), start.plusDays(3));
            assertTrue(wallets.getTotalPlatformIncome() == 5 && wallets.getPlatformFeeCount() == 1,
                    "Platform income must be strictly Tk 5 from rent");
            assertTrue(owner.getBalance() == 100 + 9 + 45 + 20, "Owner balance mismatch");
            pass(name);
        } catch (Throwable t) {
            fail(name, t.getMessage());
        }
    }

    private void checkStuckReturnAdminConfirmRules() {
        String name = "non-owner blocked; Admin confirms stuck return only after 2 days with same payment rules";
        try {
            DataStore store = new DataStore();
            FileStorage storage = FileStorage.inMemoryOnly();
            AuthService auth = new AuthService(store, storage);
            WalletService wallets = new WalletService(store, storage);
            ItemService items = new ItemService(store, storage);
            BorrowService borrows = new BorrowService(store, storage);

            Admin admin = new Admin("admin", "Admin", User.hashPassword("admin123"));
            store.addUser(admin);
            Student owner = auth.registerStudent("Owner", "SR1", "01711111301", "pass123");
            Student borrower = auth.registerStudent("Borrower", "SR2", "01711111302", "pass123");
            Student bystander = auth.registerStudent("Bystander", "SR3", "01711111303", "pass123");
            wallets.topUp(borrower, 50);

            Item calc = items.addItem(
                    owner, "Casio", ItemCategory.CALCULATOR, "Sci",
                    ItemCondition.GOOD, 25, 2, "fx-991"); // 2 days = 50 rent; late fee 20/day

            LocalDate start = LocalDate.of(2026, 4, 1);
            BorrowRequest req = borrows.requestBorrow(borrower, calc.getItemId(), 2, "Lobby", "Pickup at noon", start);
            borrows.approveRequest(owner, req.getRequestId(), start); // due Apr 3, held 50, avail 0
            borrows.markReturned(borrower, req.getRequestId(), start.plusDays(3)); // Apr 4: 1 day late -> fine 20

            boolean borrowerBlocked = false;
            try {
                borrows.confirmReturn(borrower, req.getRequestId(), start.plusDays(5));
            } catch (AuthenticationException expected) {
                borrowerBlocked = true;
            }
            boolean bystanderBlocked = false;
            try {
                borrows.confirmReturn(bystander, req.getRequestId(), start.plusDays(5));
            } catch (AuthenticationException expected) {
                bystanderBlocked = true;
            }
            boolean adminTooEarlyBlocked = false;
            try {
                borrows.confirmReturn(admin, req.getRequestId(), start.plusDays(4)); // only 1 day pending
            } catch (BusinessRuleException expected) {
                adminTooEarlyBlocked = true;
            }
            assertTrue(borrowerBlocked && bystanderBlocked && adminTooEarlyBlocked,
                    "Borrower, bystander, and early Admin confirm must all be blocked");

            // Exactly 2 days after return click (Apr 6) -> Admin can confirm with same payment rules
            borrows.confirmReturn(admin, req.getRequestId(), start.plusDays(5));
            assertTrue(req.getStatus() == RequestStatus.RETURNED && req.isSettled(), "Request must be RETURNED/settled");
            assertTrue(calc.getStatus() == ItemStatus.AVAILABLE, "Item must become AVAILABLE");
            assertTrue(borrower.getBalance() == 0 && borrower.getHeldAmount() == 0, "Borrower balance never negative");
            assertTrue(owner.getBalance() == 45, "Owner receives 50 - 5 platform fee = Tk 45");
            assertTrue(wallets.getTotalPlatformIncome() == 5, "Platform earns Tk 5 fee");
            assertTrue(req.getFinePaid() == 0 && req.getDueRemaining() == 20, "Unpayable fine saved as Tk 20 due");

            // Confirming again blocked
            boolean secondAdminBlocked = false;
            try {
                borrows.confirmReturn(admin, req.getRequestId(), start.plusDays(6));
            } catch (BusinessRuleException expected) {
                secondAdminBlocked = true;
            }
            assertTrue(secondAdminBlocked, "Second confirm by admin must be blocked");
            pass(name);
        } catch (Throwable t) {
            fail(name, t.getMessage());
        }
    }

    private void checkHeldMoneyBlockedForSecondLoan() {
        String name = "held money cannot be used for a second loan";
        try {
            DataStore store = new DataStore();
            FileStorage storage = FileStorage.inMemoryOnly();
            AuthService auth = new AuthService(store, storage);
            WalletService wallets = new WalletService(store, storage);
            ItemService items = new ItemService(store, storage);
            BorrowService borrows = new BorrowService(store, storage);

            Student owner = auth.registerStudent("Owner", "H1", "01711111401", "pass123");
            Student borrower = auth.registerStudent("Borrower", "H2", "01711111402", "pass123");
            wallets.topUp(borrower, 50);

            Item i1 = items.addItem(owner, "Book 1", ItemCategory.BOOK, "D", ItemCondition.GOOD, 45, 5, "A1");
            Item i2 = items.addItem(owner, "Book 2", ItemCategory.BOOK, "D", ItemCondition.GOOD, 10, 5, "A2");

            BorrowRequest r1 = borrows.requestBorrow(borrower, i1.getItemId(), 1, "Gate", "");
            borrows.approveRequest(owner, r1.getRequestId());
            assertTrue(borrower.getBalance() == 50 && borrower.getAvailableBalance() == 5,
                    "Expected Tk 5 available while Tk 45 held");

            boolean blockedSecondLoan = false;
            try {
                borrows.requestBorrow(borrower, i2.getItemId(), 1, "Gate", "");
            } catch (InsufficientBalanceException expected) {
                blockedSecondLoan = true;
            }
            assertTrue(blockedSecondLoan, "Held money must not cover a second loan");
            pass(name);
        } catch (Throwable t) {
            fail(name, t.getMessage());
        }
    }

    private void checkReturnNeverBlockedAndSavesUnpaidDue() {
        String name = "return is never blocked on low balance; partial fine paid and rest saved as due";
        try {
            DataStore store = new DataStore();
            FileStorage storage = FileStorage.inMemoryOnly();
            AuthService auth = new AuthService(store, storage);
            WalletService wallets = new WalletService(store, storage);
            ItemService items = new ItemService(store, storage);
            BorrowService borrows = new BorrowService(store, storage);

            Student owner = auth.registerStudent("Owner", "NB1", "01711111501", "pass123");
            Student borrower = auth.registerStudent("Borrower", "NB2", "01711111502", "pass123");
            wallets.topUp(borrower, 60);

            Item lab = items.addItem(
                    owner, "Scope", ItemCategory.LAB_EQUIPMENT, "Lab",
                    ItemCondition.GOOD, 20, 2, "EEE-201"); // rent 40, late fee 50/day

            LocalDate start = LocalDate.of(2026, 3, 1);
            BorrowRequest req = borrows.requestBorrow(borrower, lab.getItemId(), 2, "Lab 2", "", start);
            borrows.approveRequest(owner, req.getRequestId(), start); // bal=60, held=40, avail=20

            // 1 day late -> fine Tk 50, but avail is only Tk 20 -> return MUST succeed!
            borrows.markReturned(borrower, req.getRequestId(), start.plusDays(3));
            assertTrue(req.getStatus() == RequestStatus.RETURN_PENDING, "Return must never be blocked");
            assertTrue(borrower.getHeldAmount() == 40, "Only rent should be held, not fine");

            // Confirm -> pays 40 rent (fee 4, owner net 36) + 20 fine (avail), saves 30 due
            borrows.confirmReturn(owner, req.getRequestId(), start.plusDays(4));
            assertTrue(borrower.getBalance() == 0 && borrower.getHeldAmount() == 0, "Borrower balance must be Tk 0");
            assertTrue(owner.getBalance() == 56, "Owner should receive 36 net rent + 20 partial fine = Tk 56");
            assertTrue(req.getFinePaid() == 20 && req.getDueRemaining() == 30, "Expected Tk 20 paid, Tk 30 due");
            assertTrue(borrows.getTotalUnpaidDue(borrower.getUserId()) == 30, "Total unpaid due must be Tk 30");
            assertTrue(wallets.getTotalPlatformIncome() == 4, "Platform fee applies only to rent (Tk 4), not fine");
            pass(name);
        } catch (Throwable t) {
            fail(name, t.getMessage());
        }
    }

    private void checkUnpaidDueBlocksRequestAndApproval() {
        String name = "unpaid due blocks both new request and approval (even for free items)";
        try {
            DataStore store = new DataStore();
            FileStorage storage = FileStorage.inMemoryOnly();
            AuthService auth = new AuthService(store, storage);
            WalletService wallets = new WalletService(store, storage);
            ItemService items = new ItemService(store, storage);
            BorrowService borrows = new BorrowService(store, storage);

            Student owner = auth.registerStudent("Owner", "DB1", "01711111601", "pass123");
            Student borrower = auth.registerStudent("Borrower", "DB2", "01711111602", "pass123");

            Item free1 = items.addItem(owner, "Lab 1", ItemCategory.LAB_EQUIPMENT, "L", ItemCondition.GOOD, 0, 1, "EEE-1");
            Item free2 = items.addItem(owner, "Book 2", ItemCategory.BOOK, "B", ItemCondition.GOOD, 0, 2, "A");

            LocalDate start = LocalDate.of(2026, 3, 1);
            // Create a pending request BEFORE borrower owes a due
            BorrowRequest prePending = borrows.requestBorrow(borrower, free2.getItemId(), 1, "Gate", "", start);

            // Borrow & return free1 late so borrower accrues Tk 50 unpaid due
            BorrowRequest lateReq = borrows.requestBorrow(borrower, free1.getItemId(), 1, "Lab", "", start);
            borrows.approveRequest(owner, lateReq.getRequestId(), start);
            borrows.markReturned(borrower, lateReq.getRequestId(), start.plusDays(2)); // 1 day late -> Tk 50
            borrows.confirmReturn(owner, lateReq.getRequestId(), start.plusDays(2));
            assertTrue(borrows.getTotalUnpaidDue(borrower.getUserId()) == 50, "Expected Tk 50 unpaid due");

            // Cannot approve pre-existing pending request while borrower owes due
            boolean approveBlocked = false;
            try {
                borrows.approveRequest(owner, prePending.getRequestId(), start.plusDays(3));
            } catch (BusinessRuleException expected) {
                approveBlocked = true;
            }
            assertTrue(approveBlocked, "Approving a borrower with unpaid due must be blocked");

            // Cannot submit new request (even free item) while borrower owes due
            boolean requestBlocked = false;
            try {
                borrows.requestBorrow(borrower, free1.getItemId(), 1, "Lab", "", start.plusDays(3));
            } catch (BusinessRuleException expected) {
                requestBlocked = true;
            }
            assertTrue(requestBlocked, "Requesting while owing due must be blocked");
            pass(name);
        } catch (Throwable t) {
            fail(name, t.getMessage());
        }
    }

    private void checkTopUpAutoPaysDuesOldestFirst() {
        String name = "next top up auto-pays unpaid dues oldest-first and reports amount paid";
        try {
            DataStore store = new DataStore();
            FileStorage storage = FileStorage.inMemoryOnly();
            AuthService auth = new AuthService(store, storage);
            WalletService wallets = new WalletService(store, storage);
            ItemService items = new ItemService(store, storage);
            BorrowService borrows = new BorrowService(store, storage);

            Student owner1 = auth.registerStudent("Owner 1", "OF1", "01711111701", "pass123");
            Student owner2 = auth.registerStudent("Owner 2", "OF2", "01711111702", "pass123");
            Student borrower = auth.registerStudent("Borrower", "OF3", "01711111703", "pass123");

            Item i1 = items.addItem(owner1, "Old Lab", ItemCategory.LAB_EQUIPMENT, "L", ItemCondition.GOOD, 0, 1, "E1");
            Item i2 = items.addItem(owner2, "New Lab", ItemCategory.LAB_EQUIPMENT, "L", ItemCondition.GOOD, 0, 1, "E2");

            LocalDate d1 = LocalDate.of(2026, 1, 1);
            BorrowRequest rOld = borrows.requestBorrow(borrower, i1.getItemId(), 1, "Gate 1", "", d1);
            BorrowRequest rNew = borrows.requestBorrow(borrower, i2.getItemId(), 1, "Gate 2", "", d1);
            borrows.approveRequest(owner1, rOld.getRequestId(), d1);
            borrows.approveRequest(owner2, rNew.getRequestId(), d1);

            // Older due confirmed on Jan 3 (Tk 50 due to owner1)
            borrows.markReturned(borrower, rOld.getRequestId(), d1.plusDays(2));
            borrows.confirmReturn(owner1, rOld.getRequestId(), d1.plusDays(2));

            // Newer due confirmed on Jan 4 (Tk 50 due to owner2)
            borrows.markReturned(borrower, rNew.getRequestId(), d1.plusDays(2));
            borrows.confirmReturn(owner2, rNew.getRequestId(), d1.plusDays(3));

            // First top up Tk 60 -> pays Tk 50 to owner1 (oldest) and Tk 10 to owner2 (newer)
            WalletService.TopUpResult res1 = wallets.topUp(borrower, 60);
            assertTrue(res1.getDuesPaid() == 60 && res1.getRemainingDue() == 40,
                    "Expected 60 dues paid, 40 remaining");
            assertTrue(owner1.getBalance() == 50 && owner2.getBalance() == 10,
                    "Older due must be paid first");
            assertTrue(borrower.getBalance() == 0, "Borrower balance stays 0");
            assertTrue(rOld.getDueRemaining() == 0 && rNew.getDueRemaining() == 40,
                    "Old due cleared, new due partially paid");

            // Second top up Tk 70 -> clears remaining Tk 40 due and leaves Tk 30 in wallet
            WalletService.TopUpResult res2 = wallets.topUp(borrower, 70);
            assertTrue(res2.getDuesPaid() == 40 && res2.getRemainingDue() == 0,
                    "Expected 40 dues paid, 0 remaining");
            assertTrue(owner2.getBalance() == 50 && borrower.getBalance() == 30,
                    "Remaining balance should be Tk 30");
            assertTrue(borrows.getTotalUnpaidDue(borrower.getUserId()) == 0, "All dues cleared");
            pass(name);
        } catch (Throwable t) {
            fail(name, t.getMessage());
        }
    }

    private void checkLateFinesForAllCategories() {
        String name = "late fine for each item category (free items included)";
        try {
            verifyCategoryFine(ItemCategory.BOOK, "Author A", 5);
            verifyCategoryFine(ItemCategory.DRAWING_TOOL, "Compass", 10);
            verifyCategoryFine(ItemCategory.CALCULATOR, "fx-991EX", 20);
            verifyCategoryFine(ItemCategory.LAB_EQUIPMENT, "EEE-101", 50);
            pass(name);
        } catch (Throwable t) {
            fail(name, t.getMessage());
        }
    }

    private void verifyCategoryFine(ItemCategory category, String extra, int expectedDailyFine)
            throws BorrowBoxException {
        DataStore store = new DataStore();
        FileStorage storage = FileStorage.inMemoryOnly();
        AuthService auth = new AuthService(store, storage);
        WalletService wallets = new WalletService(store, storage);
        ItemService items = new ItemService(store, storage);
        BorrowService borrows = new BorrowService(store, storage);

        Student owner = auth.registerStudent("Owner", "O4", "01722222222", "pass123");
        Student borrower = auth.registerStudent("Borrower", "B4", "01733333333", "pass123");
        wallets.topUp(borrower, 300);

        Item item = items.addItem(
                owner, "Test " + category.getDisplayName(), category,
                "Desc", ItemCondition.NEW, 0, 2, extra);

        LocalDate start = LocalDate.of(2026, 1, 1);
        BorrowRequest req = borrows.requestBorrow(borrower, item.getItemId(), 2, "Library", "", start);
        borrows.approveRequest(owner, req.getRequestId(), start);
        borrows.markReturned(borrower, req.getRequestId(), start.plusDays(5)); // 3 days late
        borrows.confirmReturn(owner, req.getRequestId(), start.plusDays(7));

        int expectedFine = 3 * expectedDailyFine;
        assertTrue(req.getLateDays() == 3 && req.getLateFine() == expectedFine, category + " fine mismatch");
        assertTrue(borrower.getBalance() == 300 - expectedFine && owner.getBalance() == expectedFine,
                category + " wallet settlement mismatch");
    }

    private void checkEasyMeetingAndPhoneVisibility() {
        String name = "11-digit phone & pickup spot required; phones visible only on approved unfinished loans";
        try {
            DataStore store = new DataStore();
            FileStorage storage = FileStorage.inMemoryOnly();
            AuthService auth = new AuthService(store, storage);
            ItemService items = new ItemService(store, storage);
            BorrowService borrows = new BorrowService(store, storage);

            boolean badPhoneBlocked = false;
            try {
                auth.registerStudent("Bad", "BAD1", "017123", "pass123");
            } catch (ValidationException expected) {
                badPhoneBlocked = true;
            }
            assertTrue(badPhoneBlocked, "Non-11-digit phone must be rejected");

            Student owner = auth.registerStudent("Owner", "M1", "01710000001", "pass123");
            Student borrower = auth.registerStudent("Borrower", "M2", "01710000002", "pass123");
            Student outsider = auth.registerStudent("Outsider", "M3", "01710000003", "pass123");
            Item item = items.addItem(owner, "Book", ItemCategory.BOOK, "D", ItemCondition.GOOD, 0, 3, "A");

            boolean emptySpotBlocked = false;
            try {
                borrows.requestBorrow(borrower, item.getItemId(), 1, "   ", "Hi");
            } catch (ValidationException expected) {
                emptySpotBlocked = true;
            }
            assertTrue(emptySpotBlocked, "Blank pickup spot must be rejected");

            LocalDate today = LocalDate.now();
            BorrowRequest req = borrows.requestBorrow(borrower, item.getItemId(), 1, "TSC Gate", "", today);
            assertTrue("TSC Gate".equals(req.getPickupSpot()) && "".equals(req.getMessage()),
                    "Pickup spot stored and optional message defaults to empty");
            assertTrue("".equals(borrows.getCounterpartyPhone(borrower, req))
                    && "".equals(borrows.getCounterpartyPhone(owner, req)),
                    "Phones must stay hidden while PENDING");

            borrows.approveRequest(owner, req.getRequestId(), today);
            assertTrue("01710000001".equals(borrows.getCounterpartyPhone(borrower, req)),
                    "Borrower sees owner phone during BORROWED");
            assertTrue("01710000002".equals(borrows.getCounterpartyPhone(owner, req)),
                    "Owner sees borrower phone during BORROWED");
            assertTrue("".equals(borrows.getCounterpartyPhone(outsider, req)),
                    "Outsider must never see phones");

            borrows.markReturned(borrower, req.getRequestId(), today);
            assertTrue("01710000001".equals(borrows.getCounterpartyPhone(borrower, req))
                    && "01710000002".equals(borrows.getCounterpartyPhone(owner, req)),
                    "Phones remain visible during RETURN_PENDING");

            borrows.confirmReturn(owner, req.getRequestId(), today);
            assertTrue("".equals(borrows.getCounterpartyPhone(borrower, req))
                    && "".equals(borrows.getCounterpartyPhone(owner, req)),
                    "Phones must hide again once RETURNED");
            pass(name);
        } catch (Throwable t) {
            fail(name, t.getMessage());
        }
    }

    private void checkBorrowOwnItemAndApproveRejectsOthers() {
        String name = "borrowing own item is blocked and approving one request rejects others";
        try {
            DataStore store = new DataStore();
            FileStorage storage = FileStorage.inMemoryOnly();
            AuthService auth = new AuthService(store, storage);
            WalletService wallets = new WalletService(store, storage);
            ItemService items = new ItemService(store, storage);
            BorrowService borrows = new BorrowService(store, storage);

            Student owner = auth.registerStudent("Owner", "O6", "01755555550", "pass123");
            Student b1 = auth.registerStudent("B1", "B10", "01755555551", "pass123");
            Student b2 = auth.registerStudent("B2", "B20", "01755555552", "pass123");
            wallets.topUp(b1, 50);
            wallets.topUp(b2, 50);

            Item calc = items.addItem(
                    owner, "Casio fx-991EX", ItemCategory.CALCULATOR, "Scientific",
                    ItemCondition.NEW, 20, 5, "fx-991EX");

            boolean ownBlocked = false;
            try {
                borrows.requestBorrow(owner, calc.getItemId(), 1, "Gate", "");
            } catch (BusinessRuleException expected) {
                ownBlocked = true;
            }
            assertTrue(ownBlocked, "Borrowing own item must be blocked");

            BorrowRequest r1 = borrows.requestBorrow(b1, calc.getItemId(), 2, "Gate 1", "");
            BorrowRequest r2 = borrows.requestBorrow(b2, calc.getItemId(), 2, "Gate 2", "");
            borrows.approveRequest(owner, r2.getRequestId());

            assertTrue(r2.getStatus() == RequestStatus.BORROWED && r1.getStatus() == RequestStatus.REJECTED,
                    "Approving r2 must reject r1");
            assertTrue(b1.getHeldAmount() == 0 && b2.getHeldAmount() == 40, "Only approved borrower holds rent");
            pass(name);
        } catch (Throwable t) {
            fail(name, t.getMessage());
        }
    }

    private void checkRatingTwiceBlocked() {
        String name = "rating twice is blocked";
        try {
            DataStore store = new DataStore();
            FileStorage storage = FileStorage.inMemoryOnly();
            AuthService auth = new AuthService(store, storage);
            WalletService wallets = new WalletService(store, storage);
            ItemService items = new ItemService(store, storage);
            BorrowService borrows = new BorrowService(store, storage);
            RatingService ratings = new RatingService(store, storage);

            Student owner = auth.registerStudent("Owner", "O7", "01766666666", "pass123");
            Student borrower = auth.registerStudent("Borrower", "B7", "01766666667", "pass123");
            wallets.topUp(borrower, 50);

            Item book = items.addItem(
                    owner, "OS Concepts", ItemCategory.BOOK, "Good",
                    ItemCondition.GOOD, 10, 3, "Silberschatz");

            LocalDate today = LocalDate.now();
            BorrowRequest req = borrows.requestBorrow(borrower, book.getItemId(), 2, "Hall", "Please keep safe", today);
            borrows.approveRequest(owner, req.getRequestId(), today);
            borrows.markReturned(borrower, req.getRequestId(), today);
            borrows.confirmReturn(owner, req.getRequestId(), today);

            ratings.submitRating(borrower, req.getRequestId(), 5, "Great owner!");
            boolean blocked = false;
            try {
                ratings.submitRating(borrower, req.getRequestId(), 4, "Trying again");
            } catch (BusinessRuleException expected) {
                blocked = true;
            }
            assertTrue(blocked && owner.getRatingCount() == 1, "Second rating must be blocked");
            pass(name);
        } catch (Throwable t) {
            fail(name, t.getMessage());
        }
    }

    private void checkDataSurvivesSaveAndReload() {
        String name = "data survives save and reload (phones, pickup spot, message, holds, dues, PLATFORM_FEE)";
        Path tempDir = null;
        try {
            tempDir = Files.createTempDirectory("borrowbox-servicecheck-");
            Path tempDat = tempDir.resolve("borrowbox.dat");
            FileStorage storage = new FileStorage(tempDat);
            DataStore store = new DataStore();

            AuthService auth = new AuthService(store, storage);
            ItemService items = new ItemService(store, storage);
            WalletService wallets = new WalletService(store, storage);
            BorrowService borrows = new BorrowService(store, storage);

            Student owner = auth.registerStudent("Reload Owner", "S901", "01777777777", "secret");
            Student borrower = auth.registerStudent("Reload Borrower", "S902", "01788888888", "secret");
            wallets.topUp(borrower, 30);

            RatingService ratings = new RatingService(store, storage);
            Item created = items.addItem(
                    owner, "Saved Book", ItemCategory.LAB_EQUIPMENT, "Persisted",
                    ItemCondition.LIKE_NEW, 15, 2, "EEE-301"); // rent 30, fine 50/day
            LocalDate start = LocalDate.of(2026, 2, 1);
            BorrowRequest req = borrows.requestBorrow(borrower, created.getItemId(), 2, "Main Gate", "Call on arrival", start);
            borrows.approveRequest(owner, req.getRequestId(), start);
            borrows.markReturned(borrower, req.getRequestId(), start.plusDays(3)); // 1 day late -> Tk 50 due
            borrows.confirmReturn(owner, req.getRequestId(), start.plusDays(3));
            ratings.submitRating(borrower, req.getRequestId(), 5, "Great!");

            // Simulate diverged Student.ratings before save; reload must rebuild from DataStore.ratings
            owner.rebuildRatings(new java.util.ArrayList<>());
            storage.save(store);

            FileStorage reloader = new FileStorage(tempDat);
            DataStore reloaded = reloader.loadOrCreateSampleData().getStore();
            WalletService reloadedWallets = new WalletService(reloaded, reloader);
            BorrowService reloadedBorrows = new BorrowService(reloaded, reloader);
            Student reloadedOwner = reloaded.findStudentById("S901");
            Student reloadedBorrower = reloaded.findStudentById("S902");
            BorrowRequest reloadedReq = reloaded.findRequestById(req.getRequestId());

            assertTrue(reloadedOwner != null && "01777777777".equals(reloadedOwner.getPhoneNumber()),
                    "Owner phone must survive reload");
            assertTrue(reloadedOwner.getBalance() == 27, "Owner net rent 30 - 3 = Tk 27 expected");
            assertTrue(reloadedBorrower != null && reloadedBorrower.getBalance() == 0,
                    "Borrower balance Tk 0 expected");
            assertTrue(reloadedBorrows.getTotalUnpaidDue("S902") == 50, "Unpaid due Tk 50 must survive reload");
            assertTrue(reloadedWallets.getTotalPlatformIncome() == 3, "PLATFORM_FEE Tk 3 must survive reload");
            assertTrue(reloadedReq != null && "Main Gate".equals(reloadedReq.getPickupSpot())
                    && "Call on arrival".equals(reloadedReq.getMessage()),
                    "Pickup spot and message must survive reload");
            assertTrue(reloaded.getRatings().size() == 1 && reloadedOwner.getRatingCount() == 1,
                    "Student.ratings must resync cleanly with DataStore.ratings on reload");
            pass(name);
        } catch (Throwable t) {
            fail(name, t.getMessage());
        } finally {
            if (tempDir != null) {
                try {
                    Files.walk(tempDir)
                            .sorted((a, b) -> b.compareTo(a))
                            .forEach(p -> {
                                try {
                                    Files.deleteIfExists(p);
                                } catch (IOException ignored) {
                                }
                            });
                } catch (IOException ignored) {
                }
            }
        }
    }

    private void checkSampleDataBalancesAndRules() {
        String name = "SampleData has consistent balances, phones, pickup spots, and 10% PLATFORM_FEE";
        try {
            DataStore store = SampleData.createDefaultStore();
            WalletService wallets = new WalletService(store, FileStorage.inMemoryOnly());
            Student s101 = store.findStudentById("S101");
            Student s102 = store.findStudentById("S102");
            Student s103 = store.findStudentById("S103");
            assertTrue(s101 != null && s101.getBalance() == 30 && s101.getHeldAmount() == 0, "S101 balance mismatch");
            assertTrue(s102 != null && s102.getBalance() == 158 && s102.getHeldAmount() == 75
                    && s102.getAvailableBalance() == 83, "S102 balance/hold mismatch");
            assertTrue(s103 != null && s103.getBalance() == 0, "S103 must start at Tk 0");
            assertTrue(wallets.getTotalPlatformIncome() == 12 && wallets.getPlatformFeeCount() == 1,
                    "Platform income should be Tk 12 (10% of Tk 120)");
            assertTrue(wallets.getTotalStudentDeposits() == 200, "Total deposits should be Tk 200");
            for (Student s : store.getStudents()) {
                assertTrue(s.getPhoneNumber().matches("\\d{11}"), "Sample student phone must be 11 digits");
            }
            for (BorrowRequest r : store.getRequests()) {
                assertTrue(r.getPickupSpot() != null && !r.getPickupSpot().isBlank(),
                        "Sample request must have pickup spot");
            }
            BorrowRequest stuck = store.findRequestById("REQ-104");
            Item itm108 = store.findItemById("ITM-108");
            LocalDate today = LocalDate.now();
            assertTrue(stuck != null && stuck.getTotalRent() == 0 && stuck.getLateFine() == 0
                    && stuck.getStatus() == RequestStatus.RETURN_PENDING
                    && stuck.isStuckReturn(today) && !stuck.isOverdueOn(today)
                    && today.minusDays(3).equals(stuck.getReturnRequestedDate()),
                    "REQ-104 must be a free-item on-time return stuck for 3 days");
            assertTrue(itm108 != null && itm108.getStatus() == ItemStatus.BORROWED,
                    "ITM-108 must stay BORROWED until Admin confirms REQ-104");
            pass(name);
        } catch (Throwable t) {
            fail(name, t.getMessage());
        }
    }

    private void checkIncomingRentOrFineAutoPaysDuesOldestFirst() {
        String name = "receiving rent or fine money auto-pays unpaid dues oldest-first";
        try {
            DataStore store = new DataStore();
            FileStorage storage = FileStorage.inMemoryOnly();
            AuthService auth = new AuthService(store, storage);
            WalletService wallets = new WalletService(store, storage);
            ItemService items = new ItemService(store, storage);
            BorrowService borrows = new BorrowService(store, storage);

            Student c1 = auth.registerStudent("Creditor 1", "C1", "01711111801", "pass123");
            Student c2 = auth.registerStudent("Creditor 2", "C2", "01711111802", "pass123");
            Student debtor = auth.registerStudent("Debtor", "DR1", "01711111803", "pass123");
            Student renter = auth.registerStudent("Renter", "RN1", "01711111804", "pass123");
            wallets.topUp(renter, 200);

            Item l1 = items.addItem(c1, "Lab 1", ItemCategory.LAB_EQUIPMENT, "L", ItemCondition.GOOD, 0, 1, "E1");
            Item l2 = items.addItem(c2, "Lab 2", ItemCategory.LAB_EQUIPMENT, "L", ItemCondition.GOOD, 0, 1, "E2");
            Item dItem = items.addItem(debtor, "Debtor Book", ItemCategory.BOOK, "B", ItemCondition.GOOD, 50, 2, "A");
            Item dFree = items.addItem(debtor, "Debtor Lab", ItemCategory.LAB_EQUIPMENT, "L", ItemCondition.GOOD, 0, 1, "E3");

            LocalDate start = LocalDate.of(2026, 5, 1);
            BorrowRequest dueOld = borrows.requestBorrow(debtor, l1.getItemId(), 1, "Gate 1", "", start);
            BorrowRequest dueNew = borrows.requestBorrow(debtor, l2.getItemId(), 1, "Gate 2", "", start);
            borrows.approveRequest(c1, dueOld.getRequestId(), start);
            borrows.approveRequest(c2, dueNew.getRequestId(), start);
            borrows.markReturned(debtor, dueOld.getRequestId(), start.plusDays(2)); // Tk 50 due
            borrows.confirmReturn(c1, dueOld.getRequestId(), start.plusDays(2));
            borrows.markReturned(debtor, dueNew.getRequestId(), start.plusDays(2)); // Tk 50 due
            borrows.confirmReturn(c2, dueNew.getRequestId(), start.plusDays(3));
            assertTrue(borrows.getTotalUnpaidDue(debtor.getUserId()) == 100, "Debtor should owe Tk 100");

            // 1. Incoming rent: Tk 50 rent - Tk 5 fee = Tk 45 net -> pays Tk 45 of older due (c1), Tk 5 remains on c1
            BorrowRequest rentLoan = borrows.requestBorrow(renter, dItem.getItemId(), 1, "Lobby", "", start.plusDays(4));
            borrows.approveRequest(debtor, rentLoan.getRequestId(), start.plusDays(4));
            borrows.markReturned(renter, rentLoan.getRequestId(), start.plusDays(5));
            borrows.confirmReturn(debtor, rentLoan.getRequestId(), start.plusDays(5));
            assertTrue(c1.getBalance() == 45 && c2.getBalance() == 0 && debtor.getBalance() == 0,
                    "Incoming rent must auto-pay oldest due first");
            assertTrue(dueOld.getDueRemaining() == 5 && dueNew.getDueRemaining() == 50,
                    "Expected Tk 5 on older due and Tk 50 on newer due");

            // 2. Incoming fine: Tk 50 late fine -> clears remaining Tk 5 on c1, then Tk 45 on c2 (Tk 5 remains)
            BorrowRequest fineLoan = borrows.requestBorrow(renter, dFree.getItemId(), 1, "Hall", "", start.plusDays(6));
            borrows.approveRequest(debtor, fineLoan.getRequestId(), start.plusDays(6));
            borrows.markReturned(renter, fineLoan.getRequestId(), start.plusDays(8)); // 1 day late -> Tk 50 fine
            borrows.confirmReturn(debtor, fineLoan.getRequestId(), start.plusDays(8));
            assertTrue(c1.getBalance() == 50 && c2.getBalance() == 45 && debtor.getBalance() == 0,
                    "Incoming fine must auto-pay oldest due first");
            assertTrue(dueOld.getDueRemaining() == 0 && dueNew.getDueRemaining() == 5,
                    "Older due cleared, newer due Tk 5 remaining");
            pass(name);
        } catch (Throwable t) {
            fail(name, t.getMessage());
        }
    }

    private static void assertTrue(boolean condition, String message) {
        if (!condition) {
            throw new IllegalStateException(message);
        }
    }

    private void pass(String testName) {
        passed++;
        System.out.println("PASS: " + testName);
    }

    private void fail(String testName, String reason) {
        failed++;
        System.out.println("FAIL: " + testName + " -> " + reason);
    }
}
