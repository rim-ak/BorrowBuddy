package borrowbox.ui;

import borrowbox.model.BorrowRequest;
import borrowbox.model.Item;
import borrowbox.model.Rating;
import borrowbox.model.RequestStatus;
import borrowbox.model.Student;
import java.awt.BorderLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

/**
 * Displays the student's profile summary, average peer rating, and received rating comments.
 */
public final class ProfilePanel extends JPanel implements Refreshable {
    private static final long serialVersionUID = 1L;

    private final transient AppContext context;

    private final JLabel nameLabel = new JLabel();
    private final JLabel idRoleLabel = new JLabel();
    private final JLabel ratingVal = new JLabel();
    private final JLabel balanceVal = new JLabel();
    private final JLabel listedVal = new JLabel();
    private final JLabel completedVal = new JLabel();

    private final DefaultTableModel ratingsTableModel;

    public ProfilePanel(AppContext context) {
        this.context = context;
        setLayout(new BorderLayout(0, 16));
        setBackground(Theme.BG_APP);
        setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));

        JPanel top = new JPanel(new BorderLayout(0, 14));
        top.setBackground(Theme.BG_APP);

        JPanel infoCard = Theme.createCardPanel();
        infoCard.setLayout(new BorderLayout(0, 4));
        nameLabel.setFont(Theme.FONT_TITLE);
        nameLabel.setForeground(Theme.TEXT_PRIMARY);
        idRoleLabel.setFont(Theme.FONT_BODY);
        idRoleLabel.setForeground(Theme.TEXT_MUTED);
        infoCard.add(nameLabel, BorderLayout.NORTH);
        infoCard.add(idRoleLabel, BorderLayout.SOUTH);
        top.add(infoCard, BorderLayout.NORTH);

        JPanel statsGrid = new JPanel(new GridLayout(1, 4, 14, 0));
        statsGrid.setBackground(Theme.BG_APP);
        statsGrid.add(Theme.createStatCard("Average Rating", ratingVal, Theme.WARNING));
        statsGrid.add(Theme.createStatCard("Available Balance", balanceVal, Theme.PRIMARY));
        statsGrid.add(Theme.createStatCard("Items Listed", listedVal, Theme.SUCCESS));
        statsGrid.add(Theme.createStatCard("Completed Loans", completedVal, Theme.TEXT_PRIMARY));
        top.add(statsGrid, BorderLayout.CENTER);

        add(top, BorderLayout.NORTH);

        JPanel tableCard = Theme.createCardPanel();
        tableCard.setLayout(new BorderLayout(0, 10));
        JLabel tableTitle = new JLabel("Ratings & Feedback Received");
        tableTitle.setFont(Theme.FONT_SECTION);
        tableTitle.setForeground(Theme.TEXT_PRIMARY);
        tableCard.add(tableTitle, BorderLayout.NORTH);

        ratingsTableModel = Theme.createReadOnlyTableModel("Rating ID", "Request ID", "From Student", "Stars", "Comment", "Date");
        JTable table = new JTable(ratingsTableModel);
        Theme.styleTable(table);
        table.getColumnModel().getColumn(0).setPreferredWidth(85);
        table.getColumnModel().getColumn(1).setPreferredWidth(90);
        table.getColumnModel().getColumn(2).setPreferredWidth(180);
        table.getColumnModel().getColumn(3).setPreferredWidth(80);
        table.getColumnModel().getColumn(4).setPreferredWidth(360);
        table.getColumnModel().getColumn(5).setPreferredWidth(95);
        tableCard.add(new JScrollPane(table), BorderLayout.CENTER);

        add(tableCard, BorderLayout.CENTER);
    }

    @Override
    public void refreshData() {
        Student student = Student.fromUser(context.getAuthService().getCurrentUser());
        if (student == null) {
            return;
        }
        nameLabel.setText(student.getName());
        idRoleLabel.setText("Student ID: " + student.getUserId()
                + "   •   Role: " + student.getRole()
                + "   •   Phone: " + student.getPhoneNumber());

        ratingVal.setText(student.getFormattedRatingSummary());
        balanceVal.setText(Theme.formatTk(student.getAvailableBalance()));
        balanceVal.setForeground(Theme.TEXT_PRIMARY);

        ArrayList<Item> myItems = context.getItemService().getItemsByOwner(student.getUserId());
        listedVal.setText(String.valueOf(myItems.size()));

        int completedCount = 0;
        for (BorrowRequest r : context.getBorrowService().getBorrowedHistory(student.getUserId())) {
            if (r.getStatus() == RequestStatus.RETURNED) {
                completedCount++;
            }
        }
        for (BorrowRequest r : context.getBorrowService().getLentHistory(student.getUserId())) {
            if (r.getStatus() == RequestStatus.RETURNED) {
                completedCount++;
            }
        }
        completedVal.setText(String.valueOf(completedCount));

        ArrayList<Rating> ratings = context.getRatingService().getRatingsReceived(student.getUserId());
        ratingsTableModel.setRowCount(0);
        for (int i = ratings.size() - 1; i >= 0; i--) {
            Rating rating = ratings.get(i);
            Student from = context.getAuthService().findStudentById(rating.getFromStudentId());
            String fromDisplay = from == null
                    ? rating.getFromStudentId()
                    : from.getName() + " (" + from.getUserId() + ")";
            ratingsTableModel.addRow(new Object[]{
                    rating.getRatingId(),
                    rating.getRequestId(),
                    fromDisplay,
                    rating.getStars() + " ★",
                    rating.getComment().isEmpty() ? "(No comment)" : rating.getComment(),
                    Theme.formatDate(rating.getCreatedAt())
            });
        }
    }
}
