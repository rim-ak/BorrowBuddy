package borrowbox.ui;

import borrowbox.model.Student;
import borrowbox.model.User;
import borrowbox.service.BorrowService;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

/**
 * Admin page showing total platform income (10% PLATFORM_FEE on settled rent),
 * fee count, student deposit totals (excluded from income), and PLATFORM_FEE ledger entries.
 */
public final class AdminIncomePanel extends JPanel implements Refreshable {
    private static final long serialVersionUID = 1L;

    private final transient AppContext context;

    private final JLabel totalIncomeVal = new JLabel();
    private final JLabel feeCountVal = new JLabel();
    private final JLabel feeRateVal = new JLabel();
    private final JLabel depositsNoteVal = new JLabel();
    private final DefaultTableModel tableModel;

    public AdminIncomePanel(AppContext context) {
        this.context = context;
        setLayout(new BorderLayout(0, 14));
        setBackground(Theme.BG_APP);
        setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));

        JPanel top = new JPanel(new BorderLayout(0, 12));
        top.setBackground(Theme.BG_APP);

        JPanel kpiGrid = new JPanel(new GridLayout(1, 4, 14, 0));
        kpiGrid.setBackground(Theme.BG_APP);
        kpiGrid.add(Theme.createStatCard("Total Platform Income", totalIncomeVal, Theme.SUCCESS));
        kpiGrid.add(Theme.createStatCard("Fee Transactions", feeCountVal, Theme.PRIMARY));
        kpiGrid.add(Theme.createStatCard("Platform Fee Rate", feeRateVal, Theme.TEXT_PRIMARY));
        kpiGrid.add(Theme.createStatCard("Student Deposits (Not Income)", depositsNoteVal, Theme.WARNING));
        top.add(kpiGrid, BorderLayout.NORTH);

        JPanel banner = Theme.createCardPanel();
        banner.setLayout(new FlowLayout(FlowLayout.LEFT, 0, 0));
        JLabel note = new JLabel("Platform income counts only 10% PLATFORM_FEE charges on settled rent (rounded down). Free items, late fines, and deposits are excluded.");
        note.setFont(Theme.FONT_BODY_BOLD);
        note.setForeground(new Color(51, 65, 85));
        banner.add(note);
        top.add(banner, BorderLayout.CENTER);

        add(top, BorderLayout.NORTH);

        JPanel tableCard = Theme.createCardPanel();
        tableCard.setLayout(new BorderLayout(0, 10));
        JLabel tableTitle = new JLabel("Platform Fee Income Ledger (PLATFORM_FEE)");
        tableTitle.setFont(Theme.FONT_SECTION);
        tableTitle.setForeground(Theme.TEXT_PRIMARY);
        tableCard.add(tableTitle, BorderLayout.NORTH);

        tableModel = Theme.createReadOnlyTableModel(
                "Txn ID", "Reference", "Date", "Student ID", "Student Name", "Fee Earned", "Description");
        JTable table = new JTable(tableModel);
        Theme.styleTable(table);
        table.getColumnModel().getColumn(0).setPreferredWidth(80);
        table.getColumnModel().getColumn(1).setPreferredWidth(122);
        table.getColumnModel().getColumn(2).setPreferredWidth(96);
        table.getColumnModel().getColumn(3).setPreferredWidth(80);
        table.getColumnModel().getColumn(4).setPreferredWidth(135);
        table.getColumnModel().getColumn(5).setPreferredWidth(85);
        table.getColumnModel().getColumn(6).setPreferredWidth(350);
        tableCard.add(new JScrollPane(table), BorderLayout.CENTER);

        add(tableCard, BorderLayout.CENTER);
    }

    @Override
    public void refreshData() {
        User current = context.getAuthService().getCurrentUser();
        if (current == null || !current.isAdmin()) {
            return;
        }
        int totalIncome = context.getWalletService().getTotalPlatformIncome();
        int feeCount = context.getWalletService().getPlatformFeeCount();
        int totalDeposits = context.getWalletService().getTotalStudentDeposits();

        totalIncomeVal.setText(Theme.formatTk(totalIncome));
        feeCountVal.setText(String.valueOf(feeCount));
        feeRateVal.setText(BorrowService.PLATFORM_FEE_PERCENT + "% of Rent");
        depositsNoteVal.setText(Theme.formatTk(totalDeposits));

        ArrayList<borrowbox.model.Transaction> incomeTxs =
                context.getWalletService().getPlatformIncomeTransactions();
        tableModel.setRowCount(0);
        for (borrowbox.model.Transaction tx : incomeTxs) {
            Student student = context.getAuthService().findStudentById(tx.getUserId());
            tableModel.addRow(new Object[]{
                    tx.getTransactionId(),
                    tx.getReference(),
                    Theme.formatDate(tx.getDate()),
                    tx.getUserId(),
                    student == null ? tx.getUserId() : student.getName(),
                    "+" + Theme.formatTk(Math.abs(tx.getAmount())),
                    tx.getDescription()
            });
        }
    }
}
