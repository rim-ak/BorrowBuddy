package borrowbox.ui;

import borrowbox.model.Student;
import java.awt.BorderLayout;
import java.util.ArrayList;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

/**
 * Admin page displaying all registered students, wallet/hold/available balances,
 * earned/spent totals, ratings, and item counts.
 */
public final class AdminStudentsPanel extends JPanel implements Refreshable {
    private static final long serialVersionUID = 1L;

    private final transient AppContext context;
    private final DefaultTableModel tableModel;
    private final JLabel countLabel = new JLabel();

    public AdminStudentsPanel(AppContext context) {
        this.context = context;
        setLayout(new BorderLayout(0, 14));
        setBackground(Theme.BG_APP);
        setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));

        JPanel topCard = Theme.createCardPanel();
        topCard.setLayout(new BorderLayout());
        JLabel title = new JLabel("Registered Campus Students");
        title.setFont(Theme.FONT_SECTION);
        countLabel.setFont(Theme.FONT_BODY_BOLD);
        countLabel.setForeground(Theme.TEXT_MUTED);
        topCard.add(title, BorderLayout.WEST);
        topCard.add(countLabel, BorderLayout.EAST);
        add(topCard, BorderLayout.NORTH);

        tableModel = Theme.createReadOnlyTableModel(
                "Student ID", "Full Name", "Balance", "Held", "Available", "Unpaid Due", "Total Earned", "Total Spent", "Average Rating", "Items");
        JTable table = new JTable(tableModel);
        Theme.styleTable(table);
        table.getColumnModel().getColumn(0).setPreferredWidth(80);
        table.getColumnModel().getColumn(1).setPreferredWidth(148);
        table.getColumnModel().getColumn(2).setPreferredWidth(76);
        table.getColumnModel().getColumn(3).setPreferredWidth(70);
        table.getColumnModel().getColumn(4).setPreferredWidth(76);
        table.getColumnModel().getColumn(5).setPreferredWidth(82);
        table.getColumnModel().getColumn(6).setPreferredWidth(88);
        table.getColumnModel().getColumn(7).setPreferredWidth(84);
        table.getColumnModel().getColumn(8).setPreferredWidth(104);
        table.getColumnModel().getColumn(9).setPreferredWidth(50);

        JPanel centerCard = Theme.createCardPanel();
        centerCard.setLayout(new BorderLayout());
        centerCard.add(new JScrollPane(table), BorderLayout.CENTER);
        add(centerCard, BorderLayout.CENTER);
    }

    @Override
    public void refreshData() {
        ArrayList<Student> students = context.getAuthService().getAllStudents();
        countLabel.setText("Total Students: " + students.size());
        tableModel.setRowCount(0);
        for (Student s : students) {
            int itemCount = context.getItemService().getItemsByOwner(s.getUserId()).size();
            int unpaidDue = context.getBorrowService().getTotalUnpaidDue(s.getUserId());
            tableModel.addRow(new Object[]{
                    s.getUserId(),
                    s.getName(),
                    Theme.formatTk(s.getBalance()),
                    Theme.formatTk(s.getHeldAmount()),
                    Theme.formatTk(s.getAvailableBalance()),
                    Theme.formatTk(unpaidDue),
                    Theme.formatTk(s.getTotalEarned()),
                    Theme.formatTk(s.getTotalSpent()),
                    s.getFormattedRatingSummary(),
                    itemCount
            });
        }
    }
}
