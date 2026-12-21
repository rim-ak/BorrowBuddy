package borrowbox.ui;

import borrowbox.model.Student;
import borrowbox.model.Transaction;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridLayout;
import java.util.ArrayList;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;

/**
 * Student wallet page displaying balance, held escrow amount, available amount,
 * total earned, total spent, unpaid dues, Top Up trigger, and all 6 transaction types.
 */
public final class WalletPanel extends JPanel implements Refreshable {
    private static final long serialVersionUID = 1L;

    private final transient AppContext context;

    private final JLabel balanceVal = new JLabel();
    private final JLabel heldVal = new JLabel();
    private final JLabel availableVal = new JLabel();
    private final JLabel earnedVal = new JLabel();
    private final JLabel spentVal = new JLabel();
    private final JLabel dueVal = new JLabel();
    private final JLabel infoBanner = new JLabel();
    private final DefaultTableModel tableModel;

    public WalletPanel(AppContext context) {
        this.context = context;
        setLayout(new BorderLayout(0, 14));
        setBackground(Theme.BG_APP);
        setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));

        JPanel top = new JPanel(new BorderLayout(0, 12));
        top.setBackground(Theme.BG_APP);

        JPanel kpiRow = new JPanel(new GridLayout(1, 6, 8, 0));
        kpiRow.setBackground(Theme.BG_APP);
        kpiRow.add(Theme.createStatCard("Balance", balanceVal, Theme.TEXT_PRIMARY));
        kpiRow.add(Theme.createStatCard("Held Amount", heldVal, Theme.WARNING));
        kpiRow.add(Theme.createStatCard("Available", availableVal, Theme.PRIMARY));
        kpiRow.add(Theme.createStatCard("Total Earned", earnedVal, Theme.SUCCESS));
        kpiRow.add(Theme.createStatCard("Total Spent", spentVal, new Color(100, 116, 139)));
        kpiRow.add(Theme.createStatCard("Unpaid Due", dueVal, Theme.DANGER));
        top.add(kpiRow, BorderLayout.NORTH);

        JPanel actionStrip = Theme.createCardPanel();
        actionStrip.setLayout(new BorderLayout(12, 0));

        infoBanner.setFont(Theme.FONT_BODY_BOLD);
        actionStrip.add(infoBanner, BorderLayout.WEST);

        JPanel btnHolder = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        btnHolder.setBackground(Theme.BG_CARD);
        JButton depositBtn = new JButton("Top Up");
        Theme.stylePrimaryButton(depositBtn);
        depositBtn.addActionListener(e -> onDeposit());
        btnHolder.add(depositBtn);
        actionStrip.add(btnHolder, BorderLayout.EAST);
        top.add(actionStrip, BorderLayout.CENTER);

        add(top, BorderLayout.NORTH);

        JPanel tableCard = Theme.createCardPanel();
        tableCard.setLayout(new BorderLayout(0, 10));
        JLabel txTitle = new JLabel("Transaction History (DEPOSIT, PLATFORM_FEE, RENT_PAID, RENT_RECEIVED, FINE_PAID, FINE_RECEIVED)");
        txTitle.setFont(Theme.FONT_SECTION);
        txTitle.setForeground(Theme.TEXT_PRIMARY);
        tableCard.add(txTitle, BorderLayout.NORTH);

        tableModel = Theme.createReadOnlyTableModel(
                "Txn ID", "Reference", "Date", "Type", "Amount", "Description");
        JTable table = new JTable(tableModel);
        Theme.styleTable(table);
        table.getColumnModel().getColumn(0).setPreferredWidth(80);
        table.getColumnModel().getColumn(1).setPreferredWidth(124);
        table.getColumnModel().getColumn(2).setPreferredWidth(95);
        table.getColumnModel().getColumn(3).setPreferredWidth(130);
        table.getColumnModel().getColumn(4).setPreferredWidth(85);
        table.getColumnModel().getColumn(5).setPreferredWidth(340);
        tableCard.add(new JScrollPane(table), BorderLayout.CENTER);

        add(tableCard, BorderLayout.CENTER);
    }

    @Override
    public void refreshData() {
        Student student = Student.fromUser(context.getAuthService().getCurrentUser());
        if (student == null) {
            return;
        }
        int unpaidDue = context.getBorrowService().getTotalUnpaidDue(student.getUserId());
        balanceVal.setText(Theme.formatTk(student.getBalance()));
        heldVal.setText(Theme.formatTk(student.getHeldAmount()));
        availableVal.setText(Theme.formatTk(student.getAvailableBalance()));
        availableVal.setForeground(Theme.PRIMARY);
        earnedVal.setText(Theme.formatTk(student.getTotalEarned()));
        spentVal.setText(Theme.formatTk(student.getTotalSpent()));
        dueVal.setText(Theme.formatTk(unpaidDue));
        dueVal.setForeground(unpaidDue > 0 ? Theme.DANGER : Theme.TEXT_PRIMARY);

        if (unpaidDue > 0) {
            infoBanner.setText("You owe " + Theme.formatTk(unpaidDue) + " in unpaid late-fine dues. Your next top up pays dues automatically (oldest first).");
            infoBanner.setForeground(Theme.DANGER);
        } else {
            infoBanner.setText("Available = Balance - Held. Posting is free; Top Up accepts Tk 1 to Tk 100000 (demo only).");
            infoBanner.setForeground(new Color(71, 85, 105));
        }

        ArrayList<Transaction> txs = context.getWalletService().getTransactionsForStudent(student.getUserId());
        tableModel.setRowCount(0);
        for (Transaction tx : txs) {
            tableModel.addRow(new Object[]{
                    tx.getTransactionId(),
                    tx.getReference(),
                    Theme.formatDate(tx.getDate()),
                    tx.getType().getDisplayName(),
                    Theme.formatSignedTk(tx.getAmount()),
                    tx.getDescription()
            });
        }
    }

    private void onDeposit() {
        Frame ownerFrame = (Frame) SwingUtilities.getWindowAncestor(this);
        if (context.openDepositDialog(ownerFrame)) {
            refreshData();
        }
    }
}
