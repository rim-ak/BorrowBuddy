package borrowbox.data;

import borrowbox.exception.BorrowBoxException;
import borrowbox.model.Admin;
import borrowbox.model.Book;
import borrowbox.model.BorrowRequest;
import borrowbox.model.Calculator;
import borrowbox.model.DrawingTool;
import borrowbox.model.Item;
import borrowbox.model.ItemCondition;
import borrowbox.model.LabEquipment;
import borrowbox.model.Rating;
import borrowbox.model.Student;
import borrowbox.model.Transaction;
import borrowbox.model.TransactionType;
import borrowbox.model.User;
import java.time.LocalDate;

/**
 * Seeds BorrowBuddy with admin, 3 students (with made-up 11-digit phone numbers; S103 at Tk 0),
 * 8 free-to-post items across all 4 categories, 1 returned loan with 10% PLATFORM_FEE and ratings,
 * 1 overdue loan with held rent, 1 pending free-item request, and 1 stuck free-item return waiting 3 days.
 */
public final class SampleData {
    private SampleData() {
    }

    public static DataStore createDefaultStore() throws BorrowBoxException {
        DataStore store = new DataStore();
        LocalDate today = LocalDate.now();
        LocalDate seedDate = today.minusDays(14);

        // Admin account (admin / admin123)
        Admin admin = new Admin("admin", "Campus Admin", User.hashPassword("admin123"));
        store.addUser(admin);

        // Three student accounts (password: 1234, all start at Tk 0, made-up 11-digit phone numbers)
        String studentPassHash = User.hashPassword("1234");
        Student s101 = new Student("S101", "Arafat Rahman", "01710000101", studentPassHash);
        Student s102 = new Student("S102", "Nusrat Jahan", "01710000102", studentPassHash);
        Student s103 = new Student("S103", "Tahmid Hasan", "01710000103", studentPassHash);

        store.addUser(s101);
        store.addUser(s102);
        store.addUser(s103);

        // Demo top-ups before seeded loans. Posting items is free.
        // S103 stays at Tk 0 to demonstrate Top Up and free-item requests.
        seedDeposit(store, s101, 150, seedDate);
        seedDeposit(store, s102, 50, seedDate);

        // 8 items across all 4 categories (4 by S101, 4 by S102; posting is free)
        seedPost(store, new Book(
                store.nextItemId(),
                "Introduction to Algorithms (CLRS)",
                "Clean 3rd edition hardcover with sticky notes removed.",
                ItemCondition.GOOD,
                20,
                14,
                s101.getUserId(),
                "Cormen, Leiserson, Rivest, Stein"));

        seedPost(store, new Book(
                store.nextItemId(),
                "Effective Java (3rd Edition)",
                "Essential OOP and Java best practices textbook for CSE courses.",
                ItemCondition.LIKE_NEW,
                0,
                10,
                s102.getUserId(),
                "Joshua Bloch"));

        Item itm103 = seedPost(store, new Calculator(
                store.nextItemId(),
                "Casio fx-991EX ClassWiz",
                "High-resolution scientific calculator allowed in engineering exams.",
                ItemCondition.LIKE_NEW,
                25,
                7,
                s101.getUserId(),
                "fx-991EX"));

        seedPost(store, new Calculator(
                store.nextItemId(),
                "Casio fx-991ES Plus",
                "Reliable 2nd edition scientific calculator with slide cover.",
                ItemCondition.GOOD,
                15,
                5,
                s101.getUserId(),
                "fx-991ES Plus"));

        Item itm105 = seedPost(store, new LabEquipment(
                store.nextItemId(),
                "Digital Multimeter Kit",
                "Includes test leads and fresh 9V battery for circuit lab.",
                ItemCondition.GOOD,
                40,
                5,
                s102.getUserId(),
                "EEE-201"));

        Item itm106 = seedPost(store, new LabEquipment(
                store.nextItemId(),
                "Arduino Uno R3 Starter Set",
                "Uno board, USB cable, breadboard, and 40 jumper wires.",
                ItemCondition.NEW,
                0,
                7,
                s101.getUserId(),
                "CSE-312"));

        seedPost(store, new DrawingTool(
                store.nextItemId(),
                "Staedtler Technical Compass Set",
                "Precision compass, divider, and extension bar in hard case.",
                ItemCondition.LIKE_NEW,
                15,
                7,
                s102.getUserId(),
                "Compass & Divider Kit"));

        Item itm108 = seedPost(store, new DrawingTool(
                store.nextItemId(),
                "A3 Parallel Bar Drawing Board",
                "Lightweight drafting board with locking straightedge for Mech/Arch labs.",
                ItemCondition.GOOD,
                0,
                4,
                s102.getUserId(),
                "Drafting Board & T-Square"));

        // 1. Returned loan with ratings: S101 borrowed ITM-105 from S102 for 3 days
        //    (Tk 120 rent, 10% PLATFORM_FEE = Tk 12 taken from S102's earnings)
        BorrowRequest returnedReq = new BorrowRequest(
                store.nextRequestId(),
                itm105.getItemId(),
                s101.getUserId(),
                s102.getUserId(),
                3,
                itm105.getDailyRent(),
                today.minusDays(10),
                "EEE Lab Corridor",
                "Need it for circuit lab quiz.");
        returnedReq.approve(today.minusDays(9));
        itm105.markBorrowed();
        s101.holdFunds(returnedReq.getTotalRent());

        int rent = returnedReq.getTotalRent();
        int platformFee = rent / 10;
        returnedReq.markReturnRequested(today.minusDays(6), 0, 0);
        s101.releaseAndPayHeld(rent);
        s102.receiveEarning(rent);
        s102.payFromAvailable(platformFee);
        returnedReq.confirmReturn(today.minusDays(6), 0, 0);
        itm105.markReturned();
        store.addRequest(returnedReq);

        store.addTransaction(new Transaction(
                store.nextTransactionId(),
                s101.getUserId(),
                TransactionType.RENT_PAID,
                -rent,
                today.minusDays(6),
                "Rent paid for " + itm105.getName() + " (" + returnedReq.getRequestId() + ")",
                "RENT-" + returnedReq.getRequestId()));
        store.addTransaction(new Transaction(
                store.nextTransactionId(),
                s102.getUserId(),
                TransactionType.RENT_RECEIVED,
                rent,
                today.minusDays(6),
                "Rent received for " + itm105.getName() + " (" + returnedReq.getRequestId() + ")",
                "RENT-" + returnedReq.getRequestId()));
        store.addTransaction(new Transaction(
                store.nextTransactionId(),
                s102.getUserId(),
                TransactionType.PLATFORM_FEE,
                -platformFee,
                today.minusDays(6),
                "10% platform fee on rent for " + itm105.getName() + " (" + returnedReq.getRequestId() + ")",
                "FEE-" + returnedReq.getRequestId()));

        Rating r1 = new Rating(
                store.nextRatingId(),
                returnedReq.getRequestId(),
                s101.getUserId(),
                s102.getUserId(),
                5,
                "Clean kit and calibrated probes, smooth campus handover!",
                today.minusDays(6));
        Rating r2 = new Rating(
                store.nextRatingId(),
                returnedReq.getRequestId(),
                s102.getUserId(),
                s101.getUserId(),
                5,
                "Returned right on time and in spotless condition.",
                today.minusDays(6));
        store.addRating(r1);
        store.addRating(r2);
        s102.addRating(r1);
        s101.addRating(r2);

        // 2. Overdue active loan: S102 borrowed ITM-103 from S101 for 3 days (Tk 75 held, due 2 days ago)
        BorrowRequest overdueReq = new BorrowRequest(
                store.nextRequestId(),
                itm103.getItemId(),
                s102.getUserId(),
                s101.getUserId(),
                3,
                itm103.getDailyRent(),
                today.minusDays(6),
                "CS Dept Lobby",
                "Will return right after exam.");
        s102.holdFunds(overdueReq.getTotalRent());
        overdueReq.approve(today.minusDays(5));
        itm103.markBorrowed();
        store.addRequest(overdueReq);

        // 3. Pending request: S103 (Tk 0 wallet) requested free item ITM-106 from S101 for 4 days
        BorrowRequest pendingReq = new BorrowRequest(
                store.nextRequestId(),
                itm106.getItemId(),
                s103.getUserId(),
                s101.getUserId(),
                4,
                itm106.getDailyRent(),
                today.minusDays(1),
                "Central Library Gate",
                "Working on CSE-312 mini project.");
        store.addRequest(pendingReq);

        // 4. Stuck return (free item): S103 borrowed ITM-108 from S102 for 3 days, returned on time
        //    3 days ago, and is still awaiting owner confirmation (Admin can confirm after 2 days)
        BorrowRequest stuckReq = new BorrowRequest(
                store.nextRequestId(),
                itm108.getItemId(),
                s103.getUserId(),
                s102.getUserId(),
                3,
                itm108.getDailyRent(),
                today.minusDays(7),
                "Arch Studio Hall",
                "Need board for drafting assignment.");
        stuckReq.approve(today.minusDays(6));
        itm108.markBorrowed();
        stuckReq.markReturnRequested(today.minusDays(3), 0, 0);
        store.addRequest(stuckReq);

        return store;
    }

    private static void seedDeposit(DataStore store, Student student, int amount, LocalDate date)
            throws BorrowBoxException {
        student.deposit(amount);
        String ref = store.nextDepositReference();
        store.addTransaction(new Transaction(
                store.nextTransactionId(),
                student.getUserId(),
                TransactionType.DEPOSIT,
                amount,
                date,
                "Wallet top-up (" + ref + ")",
                ref));
    }

    private static Item seedPost(DataStore store, Item item) throws BorrowBoxException {
        store.addItem(item);
        return item;
    }
}
