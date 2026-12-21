package borrowbox.ui;

import borrowbox.model.Student;
import borrowbox.model.Transaction;
import java.awt.BorderLayout;
import java.util.ArrayList;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

/**
 * Admin page displaying all wallet transactions across campus.
 */
public final class AdminTransactionsPanel extends JPanel implements Refreshable {
    private static final long serialVersionUID = 1L;

    private final transient AppContext context;
    private final DefaultTableModel tableModel;
    private final JLabel summaryLabel = new JLabel();

    public AdminTransactionsPanel(AppContext context) {
        this.context = context;
        setLayout(new BorderLayout(0, 14));
        setBackground(Theme.BG_APP);
        setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));

        JPanel topCard = Theme.createCardPanel();
        topCard.setLayout(new BorderLayout());
        JLabel title = new JLabel("All Campus Wallet Transactions");
        title.setFont(Theme.FONT_SECTION);
        summaryLabel.setFont(Theme.FONT_BODY_BOLD);
        summaryLabel.setForeground(Theme.TEXT_MUTED);
        topCard.add(title, BorderLayout.WEST);
        topCard.add(summaryLabel, BorderLayout.EAST);
        add(topCard, BorderLayout.NORTH);

        tableModel = Theme.createReadOnlyTableModel(
                "Txn ID", "Reference", "Date", "Student ID", "Student Name", "Type", "Amount", "Description");
        JTable table = new JTable(tableModel);
        Theme.styleTable(table);
        table.getColumnModel().getColumn(0).setPreferredWidth(78);
        table.getColumnModel().getColumn(1).setPreferredWidth(124);
        table.getColumnModel().getColumn(2).setPreferredWidth(95);
        table.getColumnModel().getColumn(3).setPreferredWidth(80);
        table.getColumnModel().getColumn(4).setPreferredWidth(135);
        table.getColumnModel().getColumn(5).setPreferredWidth(120);
        table.getColumnModel().getColumn(6).setPreferredWidth(80);
        table.getColumnModel().getColumn(7).setPreferredWidth(315);

        JPanel centerCard = Theme.createCardPanel();
        centerCard.setLayout(new BorderLayout());
        centerCard.add(new JScrollPane(table), BorderLayout.CENTER);
        add(centerCard, BorderLayout.CENTER);
    }

    @Override
    public void refreshData() {
        ArrayList<Transaction> txs = context.getWalletService().getAllTransactions();
        summaryLabel.setText("Total Transactions: " + txs.size());
        tableModel.setRowCount(0);
        for (Transaction tx : txs) {
            Student student = context.getAuthService().findStudentById(tx.getUserId());
            tableModel.addRow(new Object[]{
                    tx.getTransactionId(),
                    tx.getReference(),
                    Theme.formatDate(tx.getDate()),
                    tx.getUserId(),
                    student == null ? tx.getUserId() : student.getName(),
                    tx.getType().getDisplayName(),
                    Theme.formatSignedTk(tx.getAmount()),
                    tx.getDescription()
            });
        }
    }
}
