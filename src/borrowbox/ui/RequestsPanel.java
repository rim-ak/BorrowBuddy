package borrowbox.ui;

import borrowbox.exception.BorrowBoxException;
import borrowbox.model.BorrowRequest;
import borrowbox.model.Item;
import borrowbox.model.RequestStatus;
import borrowbox.model.Student;
import borrowbox.model.User;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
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
 * Manages incoming owner approvals/return confirmations and outgoing borrower cancellations/returns.
 * Shows pickup spot and message to owners, shares phone numbers only on approved unfinished loans,
 * and highlights overdue loans in red.
 */
public final class RequestsPanel extends JPanel implements Refreshable {
    private static final long serialVersionUID = 1L;

    private final transient AppContext context;

    private final DefaultTableModel incomingModel;
    private final JTable incomingTable;
    private ArrayList<BorrowRequest> incomingList = new ArrayList<>();
    private final ArrayList<Boolean> incomingOverdueFlags = new ArrayList<>();
    private final JButton approveBtn = new JButton("Approve");
    private final JButton rejectBtn = new JButton("Reject");
    private final JButton confirmReturnBtn = new JButton("Confirm Return");
    private final JButton rateIncomingBtn = new JButton("Rate Borrower");

    private final DefaultTableModel outgoingModel;
    private final JTable outgoingTable;
    private ArrayList<BorrowRequest> outgoingList = new ArrayList<>();
    private final ArrayList<Boolean> outgoingOverdueFlags = new ArrayList<>();
    private final JButton cancelBtn = new JButton("Cancel Request");
    private final JButton markReturnBtn = new JButton("Return Item");
    private final JButton rateOutgoingBtn = new JButton("Rate Owner");
    private transient java.util.function.Consumer<BorrowRequest> rateHandler;

    public RequestsPanel(AppContext context) {
        this.context = context;
        setLayout(new BorderLayout(0, 12));
        setBackground(Theme.BG_APP);
        setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));

        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(Theme.FONT_BODY_BOLD);

        // Incoming tab (As Owner)
        incomingModel = Theme.createReadOnlyTableModel(
                "Req ID", "Item", "Borrower (Rating)", "Pickup Spot", "Message", "Phone",
                "Days", "Rent", "Due Date", "Fine", "Status");
        incomingTable = new JTable(incomingModel);
        Theme.styleTable(incomingTable);
        configureIncomingColumns(incomingTable);
        Theme.installOverdueRenderer(
                incomingTable, row -> row >= 0 && row < incomingOverdueFlags.size() && incomingOverdueFlags.get(row));
        incomingTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    showMeetingInfo(getSelectedIncoming());
                }
            }
        });
        tabs.addTab("Incoming (As Owner)", buildIncomingTab());

        // Outgoing tab (As Borrower)
        outgoingModel = Theme.createReadOnlyTableModel(
                "Req ID", "Item", "Owner (Rating)", "Pickup Spot", "Phone",
                "Days", "Rent", "Due Date", "Fine", "Status");
        outgoingTable = new JTable(outgoingModel);
        Theme.styleTable(outgoingTable);
        configureOutgoingColumns(outgoingTable);
        Theme.installOverdueRenderer(
                outgoingTable, row -> row >= 0 && row < outgoingOverdueFlags.size() && outgoingOverdueFlags.get(row));
        outgoingTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    showMeetingInfo(getSelectedOutgoing());
                }
            }
        });
        tabs.addTab("Outgoing (As Borrower)", buildOutgoingTab());

        tabs.addChangeListener(e -> updateButtonStates());
        add(tabs, BorderLayout.CENTER);
        updateButtonStates();
    }

    private static void configureIncomingColumns(JTable tbl) {
        tbl.getColumnModel().getColumn(0).setPreferredWidth(72);
        tbl.getColumnModel().getColumn(1).setPreferredWidth(145);
        tbl.getColumnModel().getColumn(2).setPreferredWidth(145);
        tbl.getColumnModel().getColumn(3).setPreferredWidth(120);
        tbl.getColumnModel().getColumn(4).setPreferredWidth(145);
        tbl.getColumnModel().getColumn(5).setPreferredWidth(96);
        tbl.getColumnModel().getColumn(6).setPreferredWidth(44);
        tbl.getColumnModel().getColumn(7).setPreferredWidth(62);
        tbl.getColumnModel().getColumn(8).setPreferredWidth(88);
        tbl.getColumnModel().getColumn(9).setPreferredWidth(62);
        tbl.getColumnModel().getColumn(10).setPreferredWidth(130);
    }

    private static void configureOutgoingColumns(JTable tbl) {
        tbl.getColumnModel().getColumn(0).setPreferredWidth(76);
        tbl.getColumnModel().getColumn(1).setPreferredWidth(165);
        tbl.getColumnModel().getColumn(2).setPreferredWidth(165);
        tbl.getColumnModel().getColumn(3).setPreferredWidth(140);
        tbl.getColumnModel().getColumn(4).setPreferredWidth(100);
        tbl.getColumnModel().getColumn(5).setPreferredWidth(46);
        tbl.getColumnModel().getColumn(6).setPreferredWidth(68);
        tbl.getColumnModel().getColumn(7).setPreferredWidth(92);
        tbl.getColumnModel().getColumn(8).setPreferredWidth(70);
        tbl.getColumnModel().getColumn(9).setPreferredWidth(140);
    }

    private JPanel buildIncomingTab() {
        JPanel card = Theme.createCardPanel();
        card.setLayout(new BorderLayout(0, 10));
        card.add(new JScrollPane(incomingTable), BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout());
        footer.setBackground(Theme.BG_CARD);
        JLabel legend = new JLabel("Red = overdue. Phone shows only during active loans. Double-click a row for full pickup info.");
        legend.setFont(Theme.FONT_SMALL);
        legend.setForeground(Theme.TEXT_MUTED);
        footer.add(legend, BorderLayout.WEST);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setBackground(Theme.BG_CARD);
        Theme.styleSuccessButton(approveBtn);
        Theme.styleDangerButton(rejectBtn);
        Theme.stylePrimaryButton(confirmReturnBtn);
        Theme.styleSecondaryButton(rateIncomingBtn);
        buttons.add(approveBtn);
        buttons.add(rejectBtn);
        buttons.add(confirmReturnBtn);
        buttons.add(rateIncomingBtn);
        footer.add(buttons, BorderLayout.EAST);

        card.add(footer, BorderLayout.SOUTH);

        incomingTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateButtonStates();
            }
        });
        approveBtn.addActionListener(e -> onApprove());
        rejectBtn.addActionListener(e -> onReject());
        confirmReturnBtn.addActionListener(e -> onConfirmReturn());
        rateIncomingBtn.addActionListener(e -> {
            BorrowRequest sel = getSelectedIncoming();
            if (sel != null && rateHandler != null) {
                rateHandler.accept(sel);
            }
        });
        return card;
    }

    private JPanel buildOutgoingTab() {
        JPanel card = Theme.createCardPanel();
        card.setLayout(new BorderLayout(0, 10));
        card.add(new JScrollPane(outgoingTable), BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout());
        footer.setBackground(Theme.BG_CARD);
        JLabel legend = new JLabel("Red = overdue. Returns are never blocked; unpaid fines become dues cleared on next top up.");
        legend.setFont(Theme.FONT_SMALL);
        legend.setForeground(Theme.TEXT_MUTED);
        footer.add(legend, BorderLayout.WEST);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setBackground(Theme.BG_CARD);
        Theme.styleDangerButton(cancelBtn);
        Theme.stylePrimaryButton(markReturnBtn);
        Theme.styleSecondaryButton(rateOutgoingBtn);
        buttons.add(cancelBtn);
        buttons.add(markReturnBtn);
        buttons.add(rateOutgoingBtn);
        footer.add(buttons, BorderLayout.EAST);

        card.add(footer, BorderLayout.SOUTH);

        outgoingTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateButtonStates();
            }
        });
        cancelBtn.addActionListener(e -> onCancel());
        markReturnBtn.addActionListener(e -> onMarkReturn());
        rateOutgoingBtn.addActionListener(e -> {
            BorrowRequest sel = getSelectedOutgoing();
            if (sel != null && rateHandler != null) {
                rateHandler.accept(sel);
            }
        });
        return card;
    }

    @Override
    public void refreshData() {
        User current = context.getAuthService().getCurrentUser();
        if (Student.fromUser(current) == null) {
            return;
        }
        BorrowRequest prevIn = getSelectedIncoming();
        String prevInId = prevIn == null ? null : prevIn.getRequestId();
        BorrowRequest prevOut = getSelectedOutgoing();
        String prevOutId = prevOut == null ? null : prevOut.getRequestId();

        LocalDate today = LocalDate.now();

        incomingList = context.getBorrowService().getIncomingRequests(current.getUserId());
        incomingModel.setRowCount(0);
        incomingOverdueFlags.clear();
        int restoreIn = -1;
        for (int i = 0; i < incomingList.size(); i++) {
            BorrowRequest req = incomingList.get(i);
            if (req.getRequestId().equals(prevInId)) {
                restoreIn = i;
            }
            boolean overdue = req.isOverdueOn(today);
            incomingOverdueFlags.add(overdue);
            incomingModel.addRow(buildIncomingRow(current, req, today, overdue));
        }
        if (restoreIn >= 0) {
            incomingTable.setRowSelectionInterval(restoreIn, restoreIn);
        }

        outgoingList = context.getBorrowService().getOutgoingRequests(current.getUserId());
        outgoingModel.setRowCount(0);
        outgoingOverdueFlags.clear();
        int restoreOut = -1;
        for (int i = 0; i < outgoingList.size(); i++) {
            BorrowRequest req = outgoingList.get(i);
            if (req.getRequestId().equals(prevOutId)) {
                restoreOut = i;
            }
            boolean overdue = req.isOverdueOn(today);
            outgoingOverdueFlags.add(overdue);
            outgoingModel.addRow(buildOutgoingRow(current, req, today, overdue));
        }
        if (restoreOut >= 0) {
            outgoingTable.setRowSelectionInterval(restoreOut, restoreOut);
        }

        updateButtonStates();
    }

    private Object[] buildIncomingRow(User viewer, BorrowRequest req, LocalDate today, boolean overdue) {
        Item item = context.getItemService().findItemById(req.getItemId());
        Student other = context.getAuthService().findStudentById(req.getBorrowerId());
        String otherLabel = other == null
                ? req.getBorrowerId()
                : other.getName() + " (" + other.getFormattedRatingSummary() + ")";
        String phone = context.getBorrowService().getCounterpartyPhone(viewer, req);
        int fine = context.getBorrowService().estimateCurrentFine(req, today);
        String fineText = fine > 0
                ? Theme.formatTk(fine) + (req.getDueRemaining() > 0 ? " (Due " + req.getDueRemaining() + ")" : "")
                : "-";
        String statusText = req.getStatus().getDisplayName() + (overdue ? " (OVERDUE)" : "");

        return new Object[]{
                req.getRequestId(),
                item == null ? req.getItemId() : item.getName(),
                otherLabel,
                req.getPickupSpot(),
                req.getMessage().isEmpty() ? "-" : req.getMessage(),
                phone.isEmpty() ? "-" : phone,
                req.getRequestedDays() + "d",
                Theme.formatTk(req.getTotalRent()),
                Theme.formatDate(req.getDueDate()),
                fineText,
                statusText
        };
    }

    private Object[] buildOutgoingRow(User viewer, BorrowRequest req, LocalDate today, boolean overdue) {
        Item item = context.getItemService().findItemById(req.getItemId());
        Student other = context.getAuthService().findStudentById(req.getOwnerId());
        String otherLabel = other == null
                ? req.getOwnerId()
                : other.getName() + " (" + other.getFormattedRatingSummary() + ")";
        String phone = context.getBorrowService().getCounterpartyPhone(viewer, req);
        int fine = context.getBorrowService().estimateCurrentFine(req, today);
        String fineText = fine > 0
                ? Theme.formatTk(fine) + (req.getDueRemaining() > 0 ? " (Due " + req.getDueRemaining() + ")" : "")
                : "-";
        String statusText = req.getStatus().getDisplayName() + (overdue ? " (OVERDUE)" : "");

        return new Object[]{
                req.getRequestId(),
                item == null ? req.getItemId() : item.getName(),
                otherLabel,
                req.getPickupSpot(),
                phone.isEmpty() ? "-" : phone,
                req.getRequestedDays() + "d",
                Theme.formatTk(req.getTotalRent()),
                Theme.formatDate(req.getDueDate()),
                fineText,
                statusText
        };
    }

    private void showMeetingInfo(BorrowRequest req) {
        User viewer = context.getAuthService().getCurrentUser();
        if (req == null || viewer == null) {
            return;
        }
        String phone = context.getBorrowService().getCounterpartyPhone(viewer, req);
        StringBuilder sb = new StringBuilder();
        sb.append("Request ID: ").append(req.getRequestId()).append("\n");
        sb.append("Status: ").append(req.getStatus().getDisplayName()).append("\n");
        sb.append("Pickup Spot: ").append(req.getPickupSpot()).append("\n");
        sb.append("Message: ").append(req.getMessage().isEmpty() ? "(None)" : req.getMessage()).append("\n");
        sb.append("Counterparty Phone: ").append(
                phone.isEmpty() ? "Hidden (shown only during active approved loan)" : phone);
        Theme.showInfo(this, sb.toString());
    }

    private BorrowRequest getSelectedIncoming() {
        int row = incomingTable.getSelectedRow();
        if (row < 0 || row >= incomingList.size()) {
            return null;
        }
        return incomingList.get(row);
    }

    private BorrowRequest getSelectedOutgoing() {
        int row = outgoingTable.getSelectedRow();
        if (row < 0 || row >= outgoingList.size()) {
            return null;
        }
        return outgoingList.get(row);
    }

    public void attachRateAction(java.util.function.Consumer<BorrowRequest> handler) {
        this.rateHandler = handler;
        updateButtonStates();
    }

    private void updateButtonStates() {
        User current = context.getAuthService().getCurrentUser();
        BorrowRequest in = getSelectedIncoming();
        approveBtn.setEnabled(in != null && in.getStatus() == RequestStatus.PENDING);
        rejectBtn.setEnabled(in != null && in.getStatus() == RequestStatus.PENDING);
        confirmReturnBtn.setEnabled(in != null && in.getStatus() == RequestStatus.RETURN_PENDING);
        rateIncomingBtn.setEnabled(rateHandler != null && current != null && in != null
                && in.getStatus() == RequestStatus.RETURNED
                && !context.getRatingService().hasRated(in.getRequestId(), current.getUserId()));

        BorrowRequest out = getSelectedOutgoing();
        cancelBtn.setEnabled(out != null && out.getStatus() == RequestStatus.PENDING);
        markReturnBtn.setEnabled(out != null && out.getStatus() == RequestStatus.BORROWED);
        rateOutgoingBtn.setEnabled(rateHandler != null && current != null && out != null
                && out.getStatus() == RequestStatus.RETURNED
                && !context.getRatingService().hasRated(out.getRequestId(), current.getUserId()));
    }

    private void onApprove() {
        BorrowRequest req = getSelectedIncoming();
        if (req == null) {
            return;
        }
        Item item = context.getItemService().findItemById(req.getItemId());
        String itemName = item == null ? req.getItemId() : item.getName();
        String msg = "Approve request " + req.getRequestId() + " for '" + itemName + "'?\n"
                + "Rent (" + Theme.formatTk(req.getTotalRent())
                + ") will be held in the borrower's wallet until return is confirmed.\n"
                + "Other pending requests for this item will be rejected.";
        if (!Theme.confirm(this, msg, "Approve Borrow Request")) {
            return;
        }
        try {
            context.getBorrowService().approveRequest(context.getAuthService().getCurrentUser(), req.getRequestId());
            context.notifyStateChanged();
            refreshData();
            Theme.showInfo(this, "Request approved! Rent is now held and item is marked borrowed.");
        } catch (BorrowBoxException ex) {
            Theme.showError(this, ex.getMessage());
        }
    }

    private void onReject() {
        BorrowRequest req = getSelectedIncoming();
        if (req == null) {
            return;
        }
        if (!Theme.confirm(this, "Reject request " + req.getRequestId() + "?", "Reject Request")) {
            return;
        }
        try {
            context.getBorrowService().rejectRequest(context.getAuthService().getCurrentUser(), req.getRequestId());
            context.notifyStateChanged();
            refreshData();
            Theme.showInfo(this, "Request rejected.");
        } catch (BorrowBoxException ex) {
            Theme.showError(this, ex.getMessage());
        }
    }

    private void onConfirmReturn() {
        BorrowRequest req = getSelectedIncoming();
        if (req == null) {
            return;
        }
        Student borrower = context.getAuthService().findStudentById(req.getBorrowerId());
        int rent = req.getTotalRent();
        int platformFee = rent / borrowbox.service.BorrowService.PLATFORM_FEE_PERCENT;
        int netRent = rent - platformFee;
        int fine = req.getLateFine();
        int borrowerAvail = borrower == null ? 0 : borrower.getAvailableBalance();
        int finePayNow = Math.min(fine, borrowerAvail);
        int unpaidDue = fine - finePayNow;

        String msg = "Confirm that you received the item back?\n\n"
                + "• Held Rent: " + Theme.formatTk(rent) + "\n"
                + "• Platform Fee (10% of rent): -" + Theme.formatTk(platformFee) + "\n"
                + "• Net Rent Earned: " + Theme.formatTk(netRent) + "\n"
                + "• Late Fine (" + req.getLateDays() + " day(s)): " + Theme.formatTk(fine) + "\n"
                + "  - Paid Now: " + Theme.formatTk(finePayNow) + "\n"
                + "  - Saved as Unpaid Due: " + Theme.formatTk(unpaidDue) + "\n"
                + "• Total Credited Now: " + Theme.formatTk(netRent + finePayNow);
        if (!Theme.confirm(this, msg, "Confirm Return")) {
            return;
        }
        try {
            context.getBorrowService().confirmReturn(context.getAuthService().getCurrentUser(), req.getRequestId());
            context.notifyStateChanged();
            refreshData();
            String result = "Return confirmed! Credited " + Theme.formatTk(netRent + finePayNow)
                    + " to your wallet (10% platform fee: " + Theme.formatTk(platformFee) + ").";
            if (req.getDueRemaining() > 0) {
                result += "\nUnpaid fine due saved: " + Theme.formatTk(req.getDueRemaining())
                        + " (auto-paid on borrower's next top up).";
            }
            Theme.showInfo(this, result);
        } catch (BorrowBoxException ex) {
            Theme.showError(this, ex.getMessage());
        }
    }

    private void onCancel() {
        BorrowRequest req = getSelectedOutgoing();
        if (req == null) {
            return;
        }
        if (!Theme.confirm(this, "Cancel pending request " + req.getRequestId() + "?", "Cancel Request")) {
            return;
        }
        try {
            context.getBorrowService().cancelRequest(context.getAuthService().getCurrentUser(), req.getRequestId());
            context.notifyStateChanged();
            refreshData();
            Theme.showInfo(this, "Request cancelled.");
        } catch (BorrowBoxException ex) {
            Theme.showError(this, ex.getMessage());
        }
    }

    private void onMarkReturn() {
        BorrowRequest req = getSelectedOutgoing();
        Student borrower = Student.fromUser(context.getAuthService().getCurrentUser());
        if (req == null || borrower == null) {
            return;
        }
        LocalDate today = LocalDate.now();
        int rent = req.getTotalRent();
        int estFine = context.getBorrowService().estimateCurrentFine(req, today);
        int lateDays = req.getRelevantLateDays(today);
        int coverableNow = Math.min(estFine, borrower.getAvailableBalance());
        int potentialDue = estFine - coverableNow;

        StringBuilder msg = new StringBuilder("Return Summary:\n")
                .append("• Held Rent: ").append(Theme.formatTk(rent)).append("\n")
                .append("• Late Fine (").append(lateDays).append(" day(s)): ").append(Theme.formatTk(estFine)).append("\n");
        if (estFine > 0) {
            msg.append("• Payable From Available Now: ").append(Theme.formatTk(coverableNow)).append("\n");
            if (potentialDue > 0) {
                msg.append("• Shortfall Saved as Unpaid Due: ").append(Theme.formatTk(potentialDue))
                        .append(" (paid automatically on next top up)\n");
            }
            msg.append("\nReturns are never blocked. ");
        } else if (req.getDueDate() != null && today.isBefore(req.getDueDate())) {
            msg.append("(Early return: no rent refund applies.)\n");
        }
        msg.append("Submit return now?");

        if (!Theme.confirm(this, msg.toString(), "Return Item")) {
            return;
        }
        try {
            context.getBorrowService().markReturned(borrower, req.getRequestId());
            context.notifyStateChanged();
            refreshData();
            Theme.showInfo(this,
                    "Return submitted! Waiting for owner confirmation.\n"
                    + "(Admin can confirm it after 2 days if it stays unconfirmed.)");
        } catch (BorrowBoxException ex) {
            Theme.showError(this, ex.getMessage());
        }
    }
}
