package borrowbox.service;

import borrowbox.data.DataStore;
import borrowbox.data.FileStorage;
import borrowbox.exception.AuthenticationException;
import borrowbox.exception.BorrowBoxException;
import borrowbox.exception.StorageException;
import borrowbox.exception.ValidationException;
import borrowbox.model.BorrowRequest;
import borrowbox.model.Item;
import borrowbox.model.Student;
import borrowbox.model.Transaction;
import borrowbox.model.TransactionType;
import borrowbox.model.User;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;

/**
 * Handles simple demo top-ups (Tk 1 to Tk 100000), automatic oldest-first repayment of unpaid
 * late-fine dues (on top-up or incoming rent/fine money), student transaction queries, and
 * 10% PLATFORM_FEE income calculations.
 */
public class WalletService {
    public static final int MIN_DEPOSIT = Student.MIN_DEPOSIT;
    public static final int MAX_DEPOSIT = Student.MAX_DEPOSIT;

    public static final class TopUpResult {
        private final Transaction depositTransaction;
        private final int duesPaid;
        private final int remainingDue;

        public TopUpResult(Transaction depositTransaction, int duesPaid, int remainingDue) {
            this.depositTransaction = depositTransaction;
            this.duesPaid = duesPaid;
            this.remainingDue = remainingDue;
        }

        public Transaction getDepositTransaction() {
            return depositTransaction;
        }

        public int getDuesPaid() {
            return duesPaid;
        }

        public int getRemainingDue() {
            return remainingDue;
        }
    }

    private static final class DuePaymentRecord {
        private final BorrowRequest request;
        private final Student payer;
        private final Student owner;
        private final int amount;
        private final Transaction paidTx;
        private final Transaction receivedTx;

        DuePaymentRecord(
                BorrowRequest request, Student payer, Student owner, int amount, Transaction paidTx, Transaction receivedTx) {
            this.request = request;
            this.payer = payer;
            this.owner = owner;
            this.amount = amount;
            this.paidTx = paidTx;
            this.receivedTx = receivedTx;
        }
    }

    private final DataStore store;
    private final FileStorage storage;

    public WalletService(DataStore store, FileStorage storage) {
        this.store = store;
        this.storage = storage;
    }

    /**
     * Adds whole Taka from 1 to 100000 immediately, records a DEPOSIT transaction,
     * and automatically pays unpaid late-fine dues oldest-first.
     */
    public TopUpResult topUp(User actor, int amount) throws BorrowBoxException {
        Student student = Student.fromUser(actor);
        if (student == null) {
            throw new AuthenticationException("Only student accounts have a wallet.");
        }
        if (amount < MIN_DEPOSIT || amount > MAX_DEPOSIT) {
            throw new ValidationException(
                    "Top-up amount must be a whole number from Tk " + MIN_DEPOSIT + " to Tk " + MAX_DEPOSIT + ".");
        }

        LocalDate today = LocalDate.now();
        String reference = store.nextDepositReference();
        Transaction depositTx = new Transaction(
                store.nextTransactionId(),
                student.getUserId(),
                TransactionType.DEPOSIT,
                amount,
                today,
                "Wallet top-up (" + reference + ")",
                reference);

        student.deposit(amount);
        store.addTransaction(depositTx);

        ArrayList<DuePaymentRecord> applied = settleUnpaidDues(store, student, today);

        try {
            storage.save(store);
        } catch (StorageException ex) {
            for (int i = applied.size() - 1; i >= 0; i--) {
                DuePaymentRecord rec = applied.get(i);
                store.removeTransaction(rec.receivedTx);
                store.removeTransaction(rec.paidTx);
                rec.request.revertDuePayment(rec.amount);
                rec.owner.revertEarning(rec.amount);
                rec.payer.revertPayment(rec.amount);
            }
            store.removeTransaction(depositTx);
            student.revertDeposit(amount);
            throw ex;
        }

        int duesPaid = 0;
        for (DuePaymentRecord rec : applied) {
            if (rec.payer.getUserId().equals(student.getUserId())) {
                duesPaid += rec.amount;
            }
        }
        int remainingDue = 0;
        for (BorrowRequest req : store.getRequests()) {
            if (req.getBorrowerId().equals(student.getUserId()) && req.getDueRemaining() > 0) {
                remainingDue += req.getDueRemaining();
            }
        }
        return new TopUpResult(depositTx, duesPaid, remainingDue);
    }

    /**
     * Automatically pays unpaid late-fine dues oldest-first whenever a student gains
     * available balance (via top-up, rent received, or fine received).
     */
    static ArrayList<DuePaymentRecord> settleUnpaidDues(DataStore store, Student initialPayer, LocalDate date)
            throws BorrowBoxException {
        ArrayDeque<Student> queue = new ArrayDeque<>();
        queue.add(initialPayer);
        ArrayList<DuePaymentRecord> applied = new ArrayList<>();
        ArrayList<BorrowRequest> allRequests = store.getRequests();

        while (!queue.isEmpty()) {
            Student payer = queue.poll();
            if (payer == null || payer.getAvailableBalance() <= 0) {
                continue;
            }
            ArrayList<BorrowRequest> unpaidRequests = new ArrayList<>();
            for (BorrowRequest req : allRequests) {
                if (req.getBorrowerId().equals(payer.getUserId()) && req.getDueRemaining() > 0) {
                    unpaidRequests.add(req);
                }
            }
            unpaidRequests.sort(Comparator
                    .comparing(BorrowRequest::getReturnedDate, Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(BorrowRequest::getReturnRequestedDate, Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparing(BorrowRequest::getRequestDate, Comparator.nullsLast(Comparator.naturalOrder()))
                    .thenComparingInt(allRequests::indexOf));

            for (BorrowRequest req : unpaidRequests) {
                int available = payer.getAvailableBalance();
                if (available <= 0) {
                    break;
                }
                Student owner = store.findStudentById(req.getOwnerId());
                if (owner == null) {
                    continue;
                }
                int pay = Math.min(req.getDueRemaining(), available);
                if (pay <= 0) {
                    continue;
                }
                Item item = store.findItemById(req.getItemId());
                String itemName = item == null ? req.getItemId() : item.getName();
                String dueRef = "DUE-" + req.getRequestId();

                payer.payFromAvailable(pay);
                owner.receiveEarning(pay);
                req.payDue(pay);

                Transaction paidTx = new Transaction(
                        store.nextTransactionId(),
                        payer.getUserId(),
                        TransactionType.FINE_PAID,
                        -pay,
                        date,
                        "Unpaid fine due paid for " + itemName + " (" + req.getRequestId() + ")",
                        dueRef);
                Transaction receivedTx = new Transaction(
                        store.nextTransactionId(),
                        owner.getUserId(),
                        TransactionType.FINE_RECEIVED,
                        pay,
                        date,
                        "Unpaid fine due received for " + itemName + " (" + req.getRequestId() + ")",
                        dueRef);
                store.addTransaction(paidTx);
                store.addTransaction(receivedTx);
                applied.add(new DuePaymentRecord(req, payer, owner, pay, paidTx, receivedTx));
                queue.add(owner);
            }
        }
        return applied;
    }

    /**
     * Returns transactions for the given student (newest first).
     */
    public ArrayList<Transaction> getTransactionsForStudent(String studentId) {
        ArrayList<Transaction> all = store.getTransactions();
        ArrayList<Transaction> result = new ArrayList<>();
        if (studentId == null) {
            return result;
        }
        for (int i = all.size() - 1; i >= 0; i--) {
            Transaction tx = all.get(i);
            if (tx.getUserId().equals(studentId)) {
                result.add(tx);
            }
        }
        return result;
    }

    /**
     * Returns all campus wallet transactions (newest first).
     */
    public ArrayList<Transaction> getAllTransactions() {
        ArrayList<Transaction> all = store.getTransactions();
        ArrayList<Transaction> reversed = new ArrayList<>(all.size());
        for (int i = all.size() - 1; i >= 0; i--) {
            reversed.add(all.get(i));
        }
        return reversed;
    }

    /**
     * Returns only PLATFORM_FEE transactions (newest first), since deposits, rent, and fines are not platform income.
     */
    public ArrayList<Transaction> getPlatformIncomeTransactions() {
        ArrayList<Transaction> all = store.getTransactions();
        ArrayList<Transaction> result = new ArrayList<>();
        for (int i = all.size() - 1; i >= 0; i--) {
            Transaction tx = all.get(i);
            if (tx.getType() == TransactionType.PLATFORM_FEE) {
                result.add(tx);
            }
        }
        return result;
    }

    /**
     * Total platform income equals the sum of 10% PLATFORM_FEE charges on settled rent.
     */
    public int getTotalPlatformIncome() {
        int total = 0;
        for (Transaction tx : store.getTransactions()) {
            if (tx.getType() == TransactionType.PLATFORM_FEE) {
                total += Math.abs(tx.getAmount());
            }
        }
        return total;
    }

    /**
     * Returns the number of PLATFORM_FEE transactions recorded.
     */
    public int getPlatformFeeCount() {
        int count = 0;
        for (Transaction tx : store.getTransactions()) {
            if (tx.getType() == TransactionType.PLATFORM_FEE) {
                count++;
            }
        }
        return count;
    }

    /**
     * Returns the total amount deposited by students (excluded from platform income).
     */
    public int getTotalStudentDeposits() {
        int total = 0;
        for (Transaction tx : store.getTransactions()) {
            if (tx.getType() == TransactionType.DEPOSIT) {
                total += tx.getAmount();
            }
        }
        return total;
    }
}
