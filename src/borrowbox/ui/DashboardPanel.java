package borrowbox.ui;

import borrowbox.model.BorrowRequest;
import borrowbox.model.Item;
import borrowbox.model.ItemStatus;
import borrowbox.model.RequestStatus;
import borrowbox.model.Student;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridLayout;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;

/**
 * Student home dashboard displaying KPI cards, quick actions, and urgent overdue/pending alerts.
 */
public final class DashboardPanel extends JPanel implements Refreshable {
    private static final long serialVersionUID = 1L;

    private final transient AppContext context;
    private final transient Consumer<String> pageNavigator;

    private final JLabel welcomeLabel = new JLabel();
    private final JLabel availableVal = new JLabel();
    private final JLabel heldVal = new JLabel();
    private final JLabel myItemsVal = new JLabel();
    private final JLabel pendingActionsVal = new JLabel();

    private final JPanel quickActionsPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
    private final DefaultTableModel alertTableModel;
    private final ArrayList<Boolean> alertOverdueFlags = new ArrayList<>();

    public DashboardPanel(AppContext context, Consumer<String> pageNavigator) {
        this.context = context;
        this.pageNavigator = pageNavigator;

        setLayout(new BorderLayout(0, 16));
        setBackground(Theme.BG_APP);
        setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));

        // Top section: welcome + KPI cards
        JPanel top = new JPanel(new BorderLayout(0, 14));
        top.setBackground(Theme.BG_APP);

        JPanel banner = Theme.createCardPanel();
        banner.setLayout(new BorderLayout(12, 8));
        welcomeLabel.setFont(Theme.FONT_TITLE);
        welcomeLabel.setForeground(Theme.TEXT_PRIMARY);
        JLabel sub = new JLabel("Overview of your available funds, held escrow, active loans, and campus requests.");
        sub.setFont(Theme.FONT_BODY);
        sub.setForeground(Theme.TEXT_MUTED);
        JPanel textCol = new JPanel(new BorderLayout(0, 4));
        textCol.setBackground(Theme.BG_CARD);
        textCol.add(welcomeLabel, BorderLayout.NORTH);
        textCol.add(sub, BorderLayout.SOUTH);
        banner.add(textCol, BorderLayout.WEST);

        quickActionsPanel.setBackground(Theme.BG_CARD);
        rebuildQuickActions(false, false);
        banner.add(quickActionsPanel, BorderLayout.EAST);
        top.add(banner, BorderLayout.NORTH);

        JPanel kpiGrid = new JPanel(new GridLayout(1, 4, 14, 0));
        kpiGrid.setBackground(Theme.BG_APP);
        kpiGrid.add(Theme.createStatCard("Available Balance", availableVal, Theme.PRIMARY));
        kpiGrid.add(Theme.createStatCard("Held in Loans", heldVal, Theme.WARNING));
        kpiGrid.add(Theme.createStatCard("My Active Listings", myItemsVal, Theme.SUCCESS));
        kpiGrid.add(Theme.createStatCard("Action Needed", pendingActionsVal, Theme.DANGER));
        top.add(kpiGrid, BorderLayout.CENTER);
        add(top, BorderLayout.NORTH);

        // Center table: urgent items (overdue loans + pending approvals/returns)
        JPanel tableCard = Theme.createCardPanel();
        tableCard.setLayout(new BorderLayout(0, 10));
        JLabel tableHeader = new JLabel("Action Needed & Overdue Loans (Highlighted in Red)");
        tableHeader.setFont(Theme.FONT_SECTION);
        tableHeader.setForeground(Theme.TEXT_PRIMARY);
        tableCard.add(tableHeader, BorderLayout.NORTH);

        alertTableModel = Theme.createReadOnlyTableModel(
                "Type", "Request ID", "Item", "Other Student", "Due Date", "Status", "Est. Fine");
        JTable alertTable = new JTable(alertTableModel);
        Theme.styleTable(alertTable);
        alertTable.getColumnModel().getColumn(0).setPreferredWidth(135);
        alertTable.getColumnModel().getColumn(1).setPreferredWidth(85);
        alertTable.getColumnModel().getColumn(2).setPreferredWidth(210);
        alertTable.getColumnModel().getColumn(3).setPreferredWidth(175);
        alertTable.getColumnModel().getColumn(4).setPreferredWidth(95);
        alertTable.getColumnModel().getColumn(5).setPreferredWidth(145);
        alertTable.getColumnModel().getColumn(6).setPreferredWidth(75);
        Theme.installOverdueRenderer(alertTable, row -> row >= 0 && row < alertOverdueFlags.size() && alertOverdueFlags.get(row));
        tableCard.add(new JScrollPane(alertTable), BorderLayout.CENTER);
        add(tableCard, BorderLayout.CENTER);
    }

    public void enableExtraQuickLinks(boolean hasRequestsPage, boolean hasWalletPage) {
        rebuildQuickActions(hasRequestsPage, hasWalletPage);
    }

    private void rebuildQuickActions(boolean hasRequestsPage, boolean hasWalletPage) {
        quickActionsPanel.removeAll();

        JButton browseBtn = new JButton("Browse Items");
        Theme.stylePrimaryButton(browseBtn);
        browseBtn.addActionListener(e -> pageNavigator.accept(MainFrame.PAGE_BROWSE));
        quickActionsPanel.add(browseBtn);

        JButton addItemBtn = new JButton("List New Item");
        Theme.styleSuccessButton(addItemBtn);
        addItemBtn.addActionListener(e -> {
            Frame ownerFrame = (Frame) SwingUtilities.getWindowAncestor(this);
            ItemDialog dialog = new ItemDialog(ownerFrame, context, null);
            dialog.setVisible(true);
            refreshData();
            context.notifyStateChanged();
        });
        quickActionsPanel.add(addItemBtn);

        if (hasRequestsPage) {
            JButton reqBtn = new JButton("View Requests");
            Theme.styleSecondaryButton(reqBtn);
            reqBtn.addActionListener(e -> pageNavigator.accept(MainFrame.PAGE_REQUESTS));
            quickActionsPanel.add(reqBtn);
        }
        if (hasWalletPage) {
            JButton walletBtn = new JButton("Wallet");
            Theme.styleSecondaryButton(walletBtn);
            walletBtn.addActionListener(e -> pageNavigator.accept(MainFrame.PAGE_WALLET));
            quickActionsPanel.add(walletBtn);
        }

        quickActionsPanel.revalidate();
        quickActionsPanel.repaint();
    }

    @Override
    public void refreshData() {
        Student student = Student.fromUser(context.getAuthService().getCurrentUser());
        if (student == null) {
            return;
        }
        LocalDate today = LocalDate.now();

        int unpaidDue = context.getBorrowService().getTotalUnpaidDue(student.getUserId());
        welcomeLabel.setText("Welcome back, " + student.getName() + " (" + student.getUserId() + ")");
        availableVal.setText(Theme.formatTk(student.getAvailableBalance()));
        availableVal.setForeground(unpaidDue > 0 ? Theme.DANGER : Theme.TEXT_PRIMARY);
        heldVal.setText(Theme.formatTk(student.getHeldAmount()));

        int activeListings = 0;
        for (Item item : context.getItemService().getItemsByOwner(student.getUserId())) {
            if (item.getStatus() != ItemStatus.UNLISTED) {
                activeListings++;
            }
        }
        myItemsVal.setText(String.valueOf(activeListings));

        ArrayList<BorrowRequest> outgoing = context.getBorrowService().getOutgoingRequests(student.getUserId());
        ArrayList<BorrowRequest> incoming = context.getBorrowService().getIncomingRequests(student.getUserId());

        int actionCount = 0;
        alertTableModel.setRowCount(0);
        alertOverdueFlags.clear();

        for (BorrowRequest req : outgoing) {
            if (req.getStatus() == RequestStatus.BORROWED || req.getStatus() == RequestStatus.RETURN_PENDING) {
                if (req.isOverdueOn(today)) {
                    actionCount++;
                    addAlertRow("Borrowing (Overdue)", req, req.getOwnerId(), today, true);
                } else if (req.getStatus() == RequestStatus.BORROWED) {
                    addAlertRow("Active Loan", req, req.getOwnerId(), today, false);
                }
            }
        }

        for (BorrowRequest req : incoming) {
            if (req.getStatus() == RequestStatus.PENDING || req.getStatus() == RequestStatus.RETURN_PENDING) {
                actionCount++;
                boolean overdue = req.isOverdueOn(today);
                String label = req.getStatus() == RequestStatus.PENDING ? "Incoming Request" : "Return to Confirm";
                addAlertRow(label, req, req.getBorrowerId(), today, overdue);
            } else if (req.getStatus() == RequestStatus.BORROWED && req.isOverdueOn(today)) {
                actionCount++;
                addAlertRow("Lent (Overdue)", req, req.getBorrowerId(), today, true);
            }
        }

        pendingActionsVal.setText(String.valueOf(actionCount));
    }

    private void addAlertRow(String kind, BorrowRequest req, String otherStudentId, LocalDate today, boolean overdue) {
        Item item = context.getItemService().findItemById(req.getItemId());
        Student other = context.getAuthService().findStudentById(otherStudentId);
        int estFine = context.getBorrowService().estimateCurrentFine(req, today);
        alertOverdueFlags.add(overdue);
        alertTableModel.addRow(new Object[]{
                kind,
                req.getRequestId(),
                item == null ? req.getItemId() : item.getName(),
                other == null ? otherStudentId : other.getName() + " (" + other.getUserId() + ")",
                Theme.formatDate(req.getDueDate()),
                req.getStatus().getDisplayName() + (overdue ? " (OVERDUE)" : ""),
                estFine > 0 ? Theme.formatTk(estFine) : "-"
        });
    }
}
