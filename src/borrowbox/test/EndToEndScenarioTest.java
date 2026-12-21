package borrowbox.test;

import borrowbox.data.DataStore;
import borrowbox.data.FileStorage;
import borrowbox.data.FileStorage.LoadResult;
import borrowbox.exception.AuthenticationException;
import borrowbox.exception.BorrowBoxException;
import borrowbox.exception.BusinessRuleException;
import borrowbox.exception.ValidationException;
import borrowbox.model.BorrowRequest;
import borrowbox.model.Item;
import borrowbox.model.ItemCategory;
import borrowbox.model.ItemCondition;
import borrowbox.model.ItemStatus;
import borrowbox.model.RequestStatus;
import borrowbox.model.Student;
import borrowbox.model.Transaction;
import borrowbox.model.TransactionType;
import borrowbox.model.User;
import borrowbox.service.AuthService;
import borrowbox.service.BorrowService;
import borrowbox.service.ItemService;
import borrowbox.service.RatingService;
import borrowbox.service.WalletService;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.stream.Stream;

/**
 * Headless end-to-end scenario verification starting from fresh SampleData on disk.
 * Uses only services and FileStorage (no JUnit, no GUI) and prints expected vs actual values.
 */
public final class EndToEndScenarioTest {
    private int passed = 0;
    private int failed = 0;

    private EndToEndScenarioTest() {
    }

    /**
     * Runs steps 1 through 9 and exits non-zero if any step fails.
     */
    public static void main(String[] args) {
        EndToEndScenarioTest test = new EndToEndScenarioTest();
        test.runScenario();
        System.out.println("--------------------------------------------------");
        System.out.println("E2E Summary: " + test.passed + " passed, " + test.failed + " failed");
        if (test.failed > 0) {
            System.exit(1);
        }
    }

    private void runScenario() {
        Path dataFile = FileStorage.DEFAULT_DATA_PATH;
        try {
            cleanDataDir(dataFile.getParent());
        } catch (IOException ex) {
            recordFail("0. Clean initial data dir", "no data files", ex.getMessage());
            return;
        }

        FileStorage storage = new FileStorage();
        DataStore store;
        try {
            LoadResult initial = storage.loadOrCreateSampleData();
            store = initial.getStore();
            if (initial.getWarningMessage() != null) {
                throw new IllegalStateException("Unexpected warning on fresh boot: " + initial.getWarningMessage());
            }
        } catch (BorrowBoxException ex) {
            recordFail("0. Boot fresh SampleData", "loaded without warning", ex.getMessage());
            return;
        }

        AuthService auth = new AuthService(store, storage);
        WalletService wallets = new WalletService(store, storage);
        ItemService items = new ItemService(store, storage);
        BorrowService borrows = new BorrowService(store, storage);
        RatingService ratings = new RatingService(store, storage);

        try {
            User admin = auth.login("admin", "admin123");
            Student s101 = auth.findStudentById("S101");
            Student s102 = auth.findStudentById("S102");
            Student s103 = auth.findStudentById("S103");

            // Step 1: S103 tops up 100
            try {
                WalletService.TopUpResult res = wallets.topUp(s103, 100);
                boolean hasDeposit = res.getDepositTransaction().getType() == TransactionType.DEPOSIT
                        && res.getDepositTransaction().getAmount() == 100;
                check("1. S103 tops up 100",
                        "balance=100, DEPOSIT=100",
                        "balance=" + s103.getBalance() + ", DEPOSIT="
                                + (hasDeposit ? res.getDepositTransaction().getAmount() : "MISSING"),
                        s103.getBalance() == 100 && hasDeposit);
            } catch (Throwable t) {
                recordFail("1. S103 tops up 100", "balance=100, DEPOSIT=100", t.toString());
            }

            // Step 2: S102 calls markReturned on REQ-102
            try {
                borrows.markReturned(s102, "REQ-102");
                BorrowRequest req102 = borrows.findRequestById("REQ-102");
                String actual = "lateDays=" + req102.getLateDays()
                        + ", lateFine=" + req102.getLateFine()
                        + ", status=" + req102.getStatus();
                check("2. S102 markReturned on REQ-102",
                        "lateDays=2, lateFine=40, status=RETURN_PENDING",
                        actual,
                        req102.getLateDays() == 2
                                && req102.getLateFine() == 40
                                && req102.getStatus() == RequestStatus.RETURN_PENDING);
            } catch (Throwable t) {
                recordFail("2. S102 markReturned on REQ-102",
                        "lateDays=2, lateFine=40, status=RETURN_PENDING", t.toString());
            }

            // Step 3: S101 approves REQ-103 (free)
            try {
                borrows.approveRequest(s101, "REQ-103");
                BorrowRequest req103 = borrows.findRequestById("REQ-103");
                Item itm106 = items.findItemById("ITM-106");
                String ownerSees = borrows.getCounterpartyPhone(s101, req103);
                String borrowerSees = borrows.getCounterpartyPhone(s103, req103);
                String actual = "itemStatus=" + itm106.getStatus()
                        + ", s101Sees=" + ownerSees
                        + ", s103Sees=" + borrowerSees;
                check("3. S101 approves REQ-103 (free)",
                        "itemStatus=BORROWED, s101Sees=01710000103, s103Sees=01710000101",
                        actual,
                        itm106.getStatus() == ItemStatus.BORROWED
                                && "01710000103".equals(ownerSees)
                                && "01710000101".equals(borrowerSees));
            } catch (Throwable t) {
                recordFail("3. S101 approves REQ-103 (free)",
                        "itemStatus=BORROWED, phones visible", t.toString());
            }

            // Step 4: S101 confirms REQ-102
            try {
                borrows.confirmReturn(s101, "REQ-102");
                int feeReq102 = findFeeAmountForRef(wallets.getPlatformIncomeTransactions(), "FEE-REQ-102");
                int rentPaidReq102 = findRentPaidForRef(wallets.getAllTransactions(), "RENT-REQ-102");
                int s102Due = borrows.getTotalUnpaidDue("S102");
                String actual = "rentMoved=" + rentPaidReq102
                        + ", fee=" + feeReq102
                        + ", s101Bal=" + s101.getBalance()
                        + ", s102Bal=" + s102.getBalance()
                        + ", s102Held=" + s102.getHeldAmount()
                        + ", s102Due=" + s102Due;
                check("4. S101 confirms REQ-102",
                        "rentMoved=75, fee=7, s101Bal=138, s102Bal=43, s102Held=0, s102Due=0",
                        actual,
                        rentPaidReq102 == 75
                                && feeReq102 == 7
                                && s101.getBalance() == 138
                                && s102.getBalance() == 43
                                && s102.getHeldAmount() == 0
                                && s102Due == 0);
            } catch (Throwable t) {
                recordFail("4. S101 confirms REQ-102",
                        "rentMoved=75, fee=7, s101Bal=138, s102Bal=43, s102Held=0, s102Due=0", t.toString());
            }

            // Step 5: Admin confirms REQ-104 (stuck)
            try {
                int s101Before = s101.getBalance();
                int s102Before = s102.getBalance();
                int s103Before = s103.getBalance();
                borrows.confirmReturn(admin, "REQ-104");
                BorrowRequest req104 = borrows.findRequestById("REQ-104");
                Item itm108 = items.findItemById("ITM-108");
                boolean noMoneyMoved = s101.getBalance() == s101Before
                        && s102.getBalance() == s102Before
                        && s103.getBalance() == s103Before;
                String actual = "status=" + req104.getStatus()
                        + ", itemStatus=" + itm108.getStatus()
                        + ", moneyMoved=" + (!noMoneyMoved);
                check("5. Admin confirms REQ-104 (stuck)",
                        "status=RETURNED, itemStatus=AVAILABLE, moneyMoved=false",
                        actual,
                        req104.getStatus() == RequestStatus.RETURNED
                                && itm108.getStatus() == ItemStatus.AVAILABLE
                                && noMoneyMoved);
            } catch (Throwable t) {
                recordFail("5. Admin confirms REQ-104 (stuck)",
                        "status=RETURNED, itemStatus=AVAILABLE, moneyMoved=false", t.toString());
            }

            // Step 6: Platform income is exactly 19
            try {
                int income = wallets.getTotalPlatformIncome();
                check("6. Platform income equals 19",
                        "income=19, feeCount=2",
                        "income=" + income + ", feeCount=" + wallets.getPlatformFeeCount(),
                        income == 19 && wallets.getPlatformFeeCount() == 2);
            } catch (Throwable t) {
                recordFail("6. Platform income equals 19", "income=19", t.toString());
            }

            // Step 7: Negative tests (run isolated cases in memory so main disk state stays exact for step 8)
            runNegativeTests(auth, wallets, borrows, ratings, s101, s103);

            // Step 8: Reload from disk and verify exact state persisted
            try {
                FileStorage reloader = new FileStorage();
                DataStore reloaded = reloader.loadOrCreateSampleData().getStore();
                WalletService rw = new WalletService(reloaded, reloader);
                BorrowService rb = new BorrowService(reloaded, reloader);
                Student rs101 = reloaded.findStudentById("S101");
                Student rs102 = reloaded.findStudentById("S102");
                Student rs103 = reloaded.findStudentById("S103");
                BorrowRequest rr102 = reloaded.findRequestById("REQ-102");
                BorrowRequest rr103 = reloaded.findRequestById("REQ-103");
                BorrowRequest rr104 = reloaded.findRequestById("REQ-104");
                Item ritm106 = reloaded.findItemById("ITM-106");
                Item ritm108 = reloaded.findItemById("ITM-108");
                boolean phonesVisible = "01710000103".equals(rb.getCounterpartyPhone(rs101, rr103))
                        && "01710000101".equals(rb.getCounterpartyPhone(rs103, rr103));
                int ratingSum = 0;
                for (Student st : reloaded.getStudents()) {
                    ratingSum += st.getRatingCount();
                }
                boolean ratingSynced = ratingSum == reloaded.getRatings().size();
                boolean depositExists = false;
                for (Transaction tx : rw.getTransactionsForStudent("S103")) {
                    if (tx.getType() == TransactionType.DEPOSIT && tx.getAmount() == 100) {
                        depositExists = true;
                    }
                }
                boolean ok = rs103.getBalance() == 100 && depositExists
                        && rr102.getStatus() == RequestStatus.RETURNED
                        && rr102.getLateDays() == 2 && rr102.getLateFine() == 40
                        && rr102.getFinePaid() == 40 && rr102.getDueRemaining() == 0
                        && rr103.getStatus() == RequestStatus.BORROWED
                        && ritm106.getStatus() == ItemStatus.BORROWED && phonesVisible
                        && rs101.getBalance() == 138 && rs102.getBalance() == 43
                        && rs102.getHeldAmount() == 0 && rb.getTotalUnpaidDue("S102") == 0
                        && rr104.getStatus() == RequestStatus.RETURNED
                        && ritm108.getStatus() == ItemStatus.AVAILABLE
                        && rw.getTotalPlatformIncome() == 19 && rw.getPlatformFeeCount() == 2
                        && ratingSynced;
                String actual = "s101=" + rs101.getBalance()
                        + ", s102=" + rs102.getBalance() + "(held=" + rs102.getHeldAmount() + ",due=" + rb.getTotalUnpaidDue("S102") + ")"
                        + ", s103=" + rs103.getBalance() + "(dep=" + depositExists + ")"
                        + ", req102=" + rr102.getStatus() + "(late=" + rr102.getLateDays() + ",fine=" + rr102.getLateFine() + ")"
                        + ", req103=" + rr103.getStatus() + "(itm106=" + ritm106.getStatus() + ",phones=" + phonesVisible + ")"
                        + ", req104=" + rr104.getStatus() + "(itm108=" + ritm108.getStatus() + ")"
                        + ", income=" + rw.getTotalPlatformIncome()
                        + ", ratingSynced=" + ratingSynced;
                check("8. Save and reload preserves all state",
                        "s101=138, s102=43(held=0,due=0), s103=100(dep=true), req102=RETURNED(late=2,fine=40), req103=BORROWED(itm106=BORROWED,phones=true), req104=RETURNED(itm108=AVAILABLE), income=19, ratingSynced=true",
                        actual,
                        ok);
            } catch (Throwable t) {
                recordFail("8. Save and reload preserves all state", "identical reloaded state", t.toString());
            }

            // Step 9: Corruption recovery test on real data/borrowbox.dat
            try {
                Files.createDirectories(dataFile.getParent());
                Files.writeString(dataFile, "NOT_A_VALID_JAVA_SERIALIZED_STREAM!!!", StandardCharsets.UTF_8);
                LoadResult recovered = new FileStorage().loadOrCreateSampleData();
                String backupName = findBackupFileName(dataFile.getParent());
                DataStore fresh = recovered.getStore();
                WalletService fw = new WalletService(fresh, FileStorage.inMemoryOnly());
                boolean ok = recovered.getWarningMessage() != null
                        && backupName != null
                        && fresh.findStudentById("S101").getBalance() == 30
                        && fresh.findStudentById("S102").getBalance() == 158
                        && fresh.findStudentById("S103").getBalance() == 0
                        && fw.getTotalPlatformIncome() == 12
                        && fresh.findRequestById("REQ-104").getStatus() == RequestStatus.RETURN_PENDING;
                String actual = "warning=" + (recovered.getWarningMessage() != null)
                        + ", backup=" + backupName
                        + ", s101=" + fresh.findStudentById("S101").getBalance()
                        + ", s102=" + fresh.findStudentById("S102").getBalance()
                        + ", s103=" + fresh.findStudentById("S103").getBalance()
                        + ", income=" + fw.getTotalPlatformIncome()
                        + ", req104=" + fresh.findRequestById("REQ-104").getStatus();
                check("9. Corruption test backs up file and reloads SampleData",
                        "warning=true, backup=borrowbox.dat.corrupt-<timestamp>.bak, s101=30, s102=158, s103=0, income=12, req104=RETURN_PENDING",
                        actual,
                        ok);
            } catch (Throwable t) {
                recordFail("9. Corruption test backs up file and reloads SampleData", "backup + fresh SampleData", t.toString());
            } finally {
                // Leave data/ clean after verification so next app launch seeds fresh data.
                try {
                    cleanDataDir(dataFile.getParent());
                } catch (IOException ignored) {
                }
            }
        } catch (Throwable t) {
            recordFail("Scenario setup", "valid logins", t.toString());
        }
    }

    private void runNegativeTests(
            AuthService auth,
            WalletService wallets,
            BorrowService borrows,
            RatingService ratings,
            Student s101,
            Student s103) {
        // 7a. Borrowing own item
        expectThrows("7a. Borrow own item", BusinessRuleException.class,
                () -> borrows.requestBorrow(s101, "ITM-101", 1, "Gate", ""));

        // 7b. Double confirmReturn on REQ-102
        expectThrows("7b. Double confirmReturn", BusinessRuleException.class,
                () -> borrows.confirmReturn(s101, "REQ-102"));

        // 7c. Double rating (S101 already rated S102 on REQ-101 in SampleData)
        expectThrows("7c. Double rating", BusinessRuleException.class,
                () -> ratings.submitRating(s101, "REQ-101", 4, "Again"));

        // 7d. Top up 0 and 100001
        expectThrows("7d-1. Top up of 0", ValidationException.class, () -> wallets.topUp(s103, 0));
        expectThrows("7d-2. Top up of 100001", ValidationException.class, () -> wallets.topUp(s103, 100001));

        // 7e. Phone not 11 digits
        expectThrows("7e. Phone not 11 digits", ValidationException.class,
                () -> auth.registerStudent("Bad Phone", "S999", "01712345", "pass123"));

        // Isolated in-memory store for 7f (duplicate pending), 7g (request with unpaid due), 7h (non-owner confirm)
        try {
            DataStore mem = new DataStore();
            FileStorage memStorage = FileStorage.inMemoryOnly();
            AuthService ma = new AuthService(mem, memStorage);
            ItemService mi = new ItemService(mem, memStorage);
            BorrowService mb = new BorrowService(mem, memStorage);

            Student owner = ma.registerStudent("Owner", "T1", "01700000001", "pass123");
            Student borrower = ma.registerStudent("Borrower", "T2", "01700000002", "pass123");
            Student other = ma.registerStudent("Other", "T3", "01700000003", "pass123");
            Item freeBook = mi.addItem(owner, "Book", ItemCategory.BOOK, "D", ItemCondition.GOOD, 0, 2, "A");
            Item freeLab = mi.addItem(owner, "Lab", ItemCategory.LAB_EQUIPMENT, "L", ItemCondition.GOOD, 0, 1, "E");

            // 7f. Second PENDING request for same item
            mb.requestBorrow(borrower, freeBook.getItemId(), 1, "Gate", "");
            expectThrows("7f. Second PENDING request for same item", BusinessRuleException.class,
                    () -> mb.requestBorrow(borrower, freeBook.getItemId(), 1, "Gate", ""));

            // 7g. Non-owner confirming a return
            LocalDate start = LocalDate.now().minusDays(3);
            BorrowRequest lateLoan = mb.requestBorrow(borrower, freeLab.getItemId(), 1, "Lab", "", start);
            mb.approveRequest(owner, lateLoan.getRequestId(), start);
            mb.markReturned(borrower, lateLoan.getRequestId(), start.plusDays(2)); // 1d late -> Tk 50 fine
            expectThrows("7g. Non-owner confirmReturn", AuthenticationException.class,
                    () -> mb.confirmReturn(other, lateLoan.getRequestId(), start.plusDays(2)));

            // 7h. Request while owing an unpaid due
            mb.confirmReturn(owner, lateLoan.getRequestId(), start.plusDays(2)); // Tk 50 unpaid due saved
            expectThrows("7h. Request while owing unpaid due", BusinessRuleException.class,
                    () -> mb.requestBorrow(borrower, freeLab.getItemId(), 1, "Lab", ""));
        } catch (Throwable t) {
            recordFail("7f-7h. Isolated negative test setup", "no setup exception", t.toString());
        }
    }

    @FunctionalInterface
    private interface ThrowingAction {
        void run() throws Throwable;
    }

    private void expectThrows(String label, Class<? extends Throwable> expectedType, ThrowingAction action) {
        try {
            action.run();
            recordFail(label, expectedType.getSimpleName(), "no exception thrown");
        } catch (Throwable actual) {
            if (expectedType.isInstance(actual)) {
                recordPass(label, expectedType.getSimpleName(),
                        actual.getClass().getSimpleName() + " (\"" + actual.getMessage() + "\")");
            } else {
                recordFail(label, expectedType.getSimpleName(),
                        actual.getClass().getSimpleName() + " (\"" + actual.getMessage() + "\")");
            }
        }
    }

    private void check(String label, String expected, String actual, boolean ok) {
        if (ok) {
            recordPass(label, expected, actual);
        } else {
            recordFail(label, expected, actual);
        }
    }

    private void recordPass(String label, String expected, String actual) {
        passed++;
        System.out.println("PASS: " + label);
        System.out.println("      expected: " + expected);
        System.out.println("      actual:   " + actual);
    }

    private void recordFail(String label, String expected, String actual) {
        failed++;
        System.out.println("FAIL: " + label);
        System.out.println("      expected: " + expected);
        System.out.println("      actual:   " + actual);
    }

    private static int findFeeAmountForRef(ArrayList<Transaction> txs, String ref) {
        for (Transaction tx : txs) {
            if (tx.getType() == TransactionType.PLATFORM_FEE && ref.equals(tx.getReference())) {
                return Math.abs(tx.getAmount());
            }
        }
        return -1;
    }

    private static int findRentPaidForRef(ArrayList<Transaction> txs, String ref) {
        for (Transaction tx : txs) {
            if (tx.getType() == TransactionType.RENT_PAID && ref.equals(tx.getReference())) {
                return Math.abs(tx.getAmount());
            }
        }
        return -1;
    }

    private static String findBackupFileName(Path dir) throws IOException {
        try (Stream<Path> stream = Files.list(dir)) {
            return stream
                    .map(p -> p.getFileName().toString())
                    .filter(name -> name.matches("borrowbox\\.dat\\.corrupt-\\d{8}-\\d{6}\\.bak"))
                    .findFirst()
                    .orElse(null);
        }
    }

    private static void cleanDataDir(Path dir) throws IOException {
        if (dir == null || !Files.exists(dir)) {
            return;
        }
        try (Stream<Path> stream = Files.list(dir)) {
            for (Path p : (Iterable<Path>) stream::iterator) {
                String name = p.getFileName().toString();
                if (name.equals("borrowbox.dat") || name.endsWith(".bak") || name.endsWith(".tmp")) {
                    Files.deleteIfExists(p);
                }
            }
        }
    }
}
