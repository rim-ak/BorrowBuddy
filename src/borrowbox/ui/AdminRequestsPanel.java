package borrowbox.ui;

import borrowbox.exception.BorrowBoxException;
import borrowbox.model.BorrowRequest;
import borrowbox.model.Item;
import borrowbox.model.RequestStatus;
import borrowbox.model.Student;
import borrowbox.service.BorrowService;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.time.LocalDate;
import java.util.ArrayList;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

/**
 * Admin page displaying all campus borrow requests and loans, highlighting overdue loans in red,
 * and allowing Admin to confirm returns that have been stuck in RETURN_PENDING for 2+ days.
 */
public final class AdminRequestsPanel extends JPanel implements Refreshable {
    private static final long serialVersionUID = 1L;

    private final transient AppContext context;
    private final DefaultTableModel tableModel;
    private final JTable table;
    private ArrayList<BorrowRequest> requestList = new ArrayList<>();
    private final ArrayList<Boolean> overdueFlags = new ArrayList<>();
    private final JLabel summaryLabel = new JLabel();
    private final JButton confirmStuckBtn = new JButton("Confirm Stuck Return");

    public AdminRequestsPanel(AppContext context) {
        this.context = context;
        setLayout(new BorderLayout(0, 14));
        setBackground(Theme.BG_APP);
        setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));

        JPanel topCard = Theme.createCardPanel();
        topCard.setLayout(new BorderLayout());
        JLabel title = new JLabel("All Campus Borrow Requests");
        title.setFont(Theme.FONT_SECTION);
        summaryLabel.setFont(Theme.FONT_BODY_BOLD);
        summaryLabel.setForeground(Theme.TEXT_MUTED);
        topCard.add(title, BorderLayout.WEST);
        topCard.add(summaryLabel, BorderLayout.EAST);
        add(topCard, BorderLayout.NORTH);

        tableModel = Theme.createReadOnlyTableModel(
                "Req ID", "Item", "Borrower", "Owner", "Requested", "Borrowed", "Due Date", "Returned", "Rent", "Fine", "Status");
        table = new JTable(tableModel);
        Theme.styleTable(table);
        table.getColumnModel().getColumn(0).setPreferredWidth(70);
        table.getColumnModel().getColumn(1).setPreferredWidth(140);
        table.getColumnModel().getColumn(2).setPreferredWidth(115);
        table.getColumnModel().getColumn(3).setPreferredWidth(115);
        table.getColumnModel().getColumn(4).setPreferredWidth(88);
        table.getColumnModel().getColumn(5).setPreferredWidth(88);
        table.getColumnModel().getColumn(6).setPreferredWidth(88);
        table.getColumnModel().getColumn(7).setPreferredWidth(88);
        table.getColumnModel().getColumn(8).setPreferredWidth(58);
        table.getColumnModel().getColumn(9).setPreferredWidth(85);
        table.getColumnModel().getColumn(10).setPreferredWidth(135);
        Theme.installOverdueRenderer(table, row -> row >= 0 && row < overdueFlags.size() && overdueFlags.get(row));

        JPanel centerCard = Theme.createCardPanel();
        centerCard.setLayout(new BorderLayout(0, 10));
        centerCard.add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout());
        footer.setBackground(Theme.BG_CARD);
        JLabel note = new JLabel("Red = overdue. Admin can confirm a RETURN_PENDING loan only after 2 days without owner confirmation.");
        note.setFont(Theme.FONT_SMALL);
        note.setForeground(Theme.TEXT_MUTED);
        footer.add(note, BorderLayout.WEST);

        JPanel btnBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        btnBar.setBackground(Theme.BG_CARD);
        Theme.stylePrimaryButton(confirmStuckBtn);
        btnBar.add(confirmStuckBtn);
        footer.add(btnBar, BorderLayout.EAST);

        centerCard.add(footer, BorderLayout.SOUTH);
        add(centerCard, BorderLayout.CENTER);

        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateButtonState();
            }
        });
        confirmStuckBtn.addActionListener(e -> onConfirmStuckReturn());
        updateButtonState();
    }

    @Override
    public void refreshData() {
        BorrowRequest prev = getSelectedRequest();
        String prevId = prev == null ? null : prev.getRequestId();

        requestList = context.getBorrowService().getAllRequests();
        LocalDate today = LocalDate.now();
        summaryLabel.setText("Total Requests: " + requestList.size());
        tableModel.setRowCount(0);
        overdueFlags.clear();

        int restoreRow = -1;
        for (int i = 0; i < requestList.size(); i++) {
            BorrowRequest req = requestList.get(i);
            if (req.getRequestId().equals(prevId)) {
                restoreRow = i;
            }
            Item item = context.getItemService().findItemById(req.getItemId());
            Student borrower = context.getAuthService().findStudentById(req.getBorrowerId());
            Student owner = context.getAuthService().findStudentById(req.getOwnerId());
            boolean overdue = req.isOverdueOn(today);
            overdueFlags.add(overdue);

            int fine = req.getStatus() == RequestStatus.RETURNED
                    ? req.getLateFine()
                    : context.getBorrowService().estimateCurrentFine(req, today);
            String fineText = fine > 0
                    ? Theme.formatTk(fine) + (req.getDueRemaining() > 0 ? " (Due " + req.getDueRemaining() + ")" : "")
                    : "Tk 0";

            String statusText = req.getStatus().getDisplayName();
            if (req.isStuckReturn(today)) {
                statusText += " (STUCK 2d+)";
            } else if (overdue) {
                statusText += " (OVERDUE)";
            }

            tableModel.addRow(new Object[]{
                    req.getRequestId(),
                    item == null ? req.getItemId() : item.getName(),
                    borrower == null ? req.getBorrowerId() : borrower.getName() + " (" + borrower.getUserId() + ")",
                    owner == null ? req.getOwnerId() : owner.getName() + " (" + owner.getUserId() + ")",
                    Theme.formatDate(req.getRequestDate()),
                    Theme.formatDate(req.getBorrowDate()),
                    Theme.formatDate(req.getDueDate()),
                    Theme.formatDate(req.getReturnedDate()),
                    Theme.formatTk(req.getTotalRent()),
                    fineText,
                    statusText
            });
        }
        if (restoreRow >= 0) {
            table.setRowSelectionInterval(restoreRow, restoreRow);
        }
        updateButtonState();
    }

    private BorrowRequest getSelectedRequest() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= requestList.size()) {
            return null;
        }
        return requestList.get(row);
    }

    private void updateButtonState() {
        BorrowRequest selected = getSelectedRequest();
        confirmStuckBtn.setEnabled(selected != null && selected.isStuckReturn(LocalDate.now()));
    }

    private void onConfirmStuckReturn() {
        BorrowRequest req = getSelectedRequest();
        if (req == null) {
            return;
        }
        Student borrower = context.getAuthService().findStudentById(req.getBorrowerId());
        int rent = req.getTotalRent();
        int platformFee = rent / BorrowService.PLATFORM_FEE_PERCENT;
        int netRent = rent - platformFee;
        int fine = req.getLateFine();
        int finePayNow = Math.min(fine, borrower == null ? 0 : borrower.getAvailableBalance());
        int unpaidDue = fine - finePayNow;

        String msg = "Confirm stuck return " + req.getRequestId() + " on behalf of the owner?\n\n"
                + "• Held Rent: " + Theme.formatTk(rent) + "\n"
                + "• Platform Fee (10%): -" + Theme.formatTk(platformFee) + "\n"
                + "• Net Rent to Owner: " + Theme.formatTk(netRent) + "\n"
                + "• Late Fine: " + Theme.formatTk(fine)
                + " (Paid now: " + Theme.formatTk(finePayNow) + ", Due saved: " + Theme.formatTk(unpaidDue) + ")";
        if (!Theme.confirm(this, msg, "Confirm Stuck Return")) {
            return;
        }
        try {
            context.getBorrowService().confirmReturn(context.getAuthService().getCurrentUser(), req.getRequestId());
            refreshData();
            Theme.showInfo(this,
                    "Stuck return confirmed! Rent net " + Theme.formatTk(netRent)
                            + " + fine paid " + Theme.formatTk(finePayNow) + " settled (Due saved: "
                            + Theme.formatTk(req.getDueRemaining()) + ").");
        } catch (BorrowBoxException ex) {
            Theme.showError(this, ex.getMessage());
        }
    }
}
