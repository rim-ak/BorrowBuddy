package borrowbox.ui;

import borrowbox.model.BorrowRequest;
import borrowbox.model.Item;
import borrowbox.model.RequestStatus;
import borrowbox.model.Student;
import borrowbox.model.User;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.time.LocalDate;
import java.util.ArrayList;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

/**
 * Displays "Borrowed by me" and "Lent by me" history views with dates, rent, fine,
 * status, and overdue highlighting. Rating action is attached here in Phase 6.
 */
public final class HistoryPanel extends JPanel implements Refreshable {
    private static final long serialVersionUID = 1L;

    private final transient AppContext context;

    private final DefaultTableModel borrowedModel;
    private final JTable borrowedTable;
    private ArrayList<BorrowRequest> borrowedList = new ArrayList<>();
    private final ArrayList<Boolean> borrowedOverdueFlags = new ArrayList<>();

    private final DefaultTableModel lentModel;
    private final JTable lentTable;
    private ArrayList<BorrowRequest> lentList = new ArrayList<>();
    private final ArrayList<Boolean> lentOverdueFlags = new ArrayList<>();

    private final JTabbedPane tabs = new JTabbedPane();
    private final JPanel footerActions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
    private JButton rateButton;

    public HistoryPanel(AppContext context) {
        this.context = context;
        setLayout(new BorderLayout(0, 12));
        setBackground(Theme.BG_APP);
        setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));

        borrowedModel = Theme.createReadOnlyTableModel(
                "Req ID", "Item", "Category", "Owner", "Phone", "Borrowed", "Due Date", "Returned", "Days", "Rent", "Fine", "Status", "Rating");
        borrowedTable = new JTable(borrowedModel);
        Theme.styleTable(borrowedTable);
        configureHistoryColumns(borrowedTable);
        Theme.installOverdueRenderer(
                borrowedTable, row -> row >= 0 && row < borrowedOverdueFlags.size() && borrowedOverdueFlags.get(row));

        lentModel = Theme.createReadOnlyTableModel(
                "Req ID", "Item", "Category", "Borrower", "Phone", "Borrowed", "Due Date", "Returned", "Days", "Rent", "Fine", "Status", "Rating");
        lentTable = new JTable(lentModel);
        Theme.styleTable(lentTable);
        configureHistoryColumns(lentTable);
        Theme.installOverdueRenderer(
                lentTable, row -> row >= 0 && row < lentOverdueFlags.size() && lentOverdueFlags.get(row));

        tabs.setFont(Theme.FONT_BODY_BOLD);
        tabs.addTab("Borrowed by me", wrapTableTab(borrowedTable));
        tabs.addTab("Lent by me", wrapTableTab(lentTable));
        tabs.addChangeListener(e -> updateRateButtonState());

        borrowedTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateRateButtonState();
            }
        });
        lentTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateRateButtonState();
            }
        });

        JPanel card = Theme.createCardPanel();
        card.setLayout(new BorderLayout(0, 10));
        card.add(tabs, BorderLayout.CENTER);

        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setBackground(Theme.BG_CARD);
        JLabel note = new JLabel("Red = overdue. Phone shows only during active approved loans. A 10% fee applies to settled rent.");
        note.setFont(Theme.FONT_SMALL);
        note.setForeground(Theme.TEXT_MUTED);
        bottom.add(note, BorderLayout.WEST);

        footerActions.setBackground(Theme.BG_CARD);
        bottom.add(footerActions, BorderLayout.EAST);
        card.add(bottom, BorderLayout.SOUTH);

        add(card, BorderLayout.CENTER);
    }

    private static void configureHistoryColumns(JTable tbl) {
        tbl.getColumnModel().getColumn(0).setPreferredWidth(68);
        tbl.getColumnModel().getColumn(1).setPreferredWidth(135);
        tbl.getColumnModel().getColumn(2).setPreferredWidth(88);
        tbl.getColumnModel().getColumn(3).setPreferredWidth(118);
        tbl.getColumnModel().getColumn(4).setPreferredWidth(92);
        tbl.getColumnModel().getColumn(5).setPreferredWidth(84);
        tbl.getColumnModel().getColumn(6).setPreferredWidth(84);
        tbl.getColumnModel().getColumn(7).setPreferredWidth(84);
        tbl.getColumnModel().getColumn(8).setPreferredWidth(42);
        tbl.getColumnModel().getColumn(9).setPreferredWidth(62);
        tbl.getColumnModel().getColumn(10).setPreferredWidth(84);
        tbl.getColumnModel().getColumn(11).setPreferredWidth(120);
        tbl.getColumnModel().getColumn(12).setPreferredWidth(84);
    }

    private static JPanel wrapTableTab(JTable tbl) {
        JPanel p = new JPanel(new BorderLayout());
        p.setBackground(Theme.BG_CARD);
        p.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));
        p.add(new JScrollPane(tbl), BorderLayout.CENTER);
        return p;
    }

    public void attachRateAction(java.util.function.Consumer<BorrowRequest> onRate) {
        if (rateButton != null) {
            return;
        }
        rateButton = new JButton("Rate Selected");
        Theme.stylePrimaryButton(rateButton);
        rateButton.addActionListener(e -> {
            BorrowRequest selected = getSelectedActiveRequest();
            if (selected != null) {
                onRate.accept(selected);
            }
        });
        footerActions.add(rateButton);
        updateRateButtonState();
    }

    @Override
    public void refreshData() {
        User current = context.getAuthService().getCurrentUser();
        if (Student.fromUser(current) == null) {
            return;
        }
        int prevBorrowedRow = borrowedTable.getSelectedRow();
        String prevBorrowedId = (prevBorrowedRow >= 0 && prevBorrowedRow < borrowedList.size())
                ? borrowedList.get(prevBorrowedRow).getRequestId() : null;
        int prevLentRow = lentTable.getSelectedRow();
        String prevLentId = (prevLentRow >= 0 && prevLentRow < lentList.size())
                ? lentList.get(prevLentRow).getRequestId() : null;

        LocalDate today = LocalDate.now();
        String uid = current.getUserId();

        borrowedList = context.getBorrowService().getBorrowedHistory(uid);
        borrowedModel.setRowCount(0);
        borrowedOverdueFlags.clear();
        int restoreBorrowed = -1;
        for (int i = 0; i < borrowedList.size(); i++) {
            BorrowRequest req = borrowedList.get(i);
            if (req.getRequestId().equals(prevBorrowedId)) {
                restoreBorrowed = i;
            }
            boolean overdue = req.isOverdueOn(today);
            borrowedOverdueFlags.add(overdue);
            borrowedModel.addRow(buildHistoryRow(current, req, req.getOwnerId(), uid, today, overdue));
        }
        if (restoreBorrowed >= 0) {
            borrowedTable.setRowSelectionInterval(restoreBorrowed, restoreBorrowed);
        }

        lentList = context.getBorrowService().getLentHistory(uid);
        lentModel.setRowCount(0);
        lentOverdueFlags.clear();
        int restoreLent = -1;
        for (int i = 0; i < lentList.size(); i++) {
            BorrowRequest req = lentList.get(i);
            if (req.getRequestId().equals(prevLentId)) {
                restoreLent = i;
            }
            boolean overdue = req.isOverdueOn(today);
            lentOverdueFlags.add(overdue);
            lentModel.addRow(buildHistoryRow(current, req, req.getBorrowerId(), uid, today, overdue));
        }
        if (restoreLent >= 0) {
            lentTable.setRowSelectionInterval(restoreLent, restoreLent);
        }

        updateRateButtonState();
    }

    private Object[] buildHistoryRow(
            User viewer, BorrowRequest req, String otherStudentId, String currentStudentId, LocalDate today, boolean overdue) {
        Item item = context.getItemService().findItemById(req.getItemId());
        Student other = context.getAuthService().findStudentById(otherStudentId);
        String phone = context.getBorrowService().getCounterpartyPhone(viewer, req);

        int fineDisplay = req.getStatus() == RequestStatus.RETURNED
                ? req.getLateFine()
                : context.getBorrowService().estimateCurrentFine(req, today);
        String fineText = fineDisplay > 0
                ? Theme.formatTk(fineDisplay) + (req.getDueRemaining() > 0 ? " (Due " + req.getDueRemaining() + ")" : "")
                : "Tk 0";

        String ratingText;
        if (req.getStatus() != RequestStatus.RETURNED) {
            ratingText = "-";
        } else if (context.getRatingService().hasRated(req.getRequestId(), currentStudentId)) {
            ratingText = "Rated";
        } else {
            ratingText = "Pending Rating";
        }

        return new Object[]{
                req.getRequestId(),
                item == null ? req.getItemId() : item.getName(),
                item == null ? "-" : item.getCategory().getDisplayName(),
                other == null ? otherStudentId : other.getName() + " (" + other.getUserId() + ")",
                phone.isEmpty() ? "-" : phone,
                Theme.formatDate(req.getBorrowDate()),
                Theme.formatDate(req.getDueDate()),
                Theme.formatDate(req.getReturnedDate()),
                req.getRequestedDays() + "d",
                Theme.formatTk(req.getTotalRent()),
                fineText,
                req.getStatus().getDisplayName() + (overdue ? " (OVERDUE)" : ""),
                ratingText
        };
    }

    private BorrowRequest getSelectedActiveRequest() {
        int tabIndex = tabs.getSelectedIndex();
        if (tabIndex == 0) {
            int row = borrowedTable.getSelectedRow();
            return (row >= 0 && row < borrowedList.size()) ? borrowedList.get(row) : null;
        }
        int row = lentTable.getSelectedRow();
        return (row >= 0 && row < lentList.size()) ? lentList.get(row) : null;
    }

    private void updateRateButtonState() {
        if (rateButton == null) {
            return;
        }
        BorrowRequest selected = getSelectedActiveRequest();
        User current = context.getAuthService().getCurrentUser();
        boolean canRate = selected != null
                && current != null
                && selected.getStatus() == RequestStatus.RETURNED
                && !context.getRatingService().hasRated(selected.getRequestId(), current.getUserId());
        rateButton.setEnabled(canRate);
    }
}
