package borrowbox.ui;

import borrowbox.model.Item;
import borrowbox.model.Student;
import java.awt.BorderLayout;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

/**
 * Read-only modal dialog showing full item metadata, polymorphic category details, and owner rating.
 */
public final class ItemDetailsDialog extends JDialog {
    private static final long serialVersionUID = 1L;

    public ItemDetailsDialog(Frame ownerFrame, AppContext context, Item item) {
        super(ownerFrame, "Item Details - " + item.getItemId(), true);
        setSize(480, 420);
        setLocationRelativeTo(ownerFrame);
        setResizable(false);

        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBackground(Theme.BG_CARD);
        root.setBorder(BorderFactory.createEmptyBorder(18, 20, 16, 20));

        JLabel title = new JLabel(item.getName());
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.TEXT_PRIMARY);
        root.add(title, BorderLayout.NORTH);

        JPanel grid = new JPanel(new GridBagLayout());
        grid.setBackground(Theme.BG_CARD);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 4, 5, 10);
        gbc.anchor = GridBagConstraints.NORTHWEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;

        Student owner = context.getAuthService().findStudentById(item.getOwnerId());
        String ownerText = owner == null
                ? item.getOwnerId()
                : owner.getName() + " (" + owner.getUserId() + ")  •  " + owner.getFormattedRatingSummary();

        int row = 0;
        addField(grid, gbc, row++, "Item ID", item.getItemId());
        addField(grid, gbc, row++, "Category", item.getCategory().getDisplayName());
        addField(grid, gbc, row++, item.getExtraFieldLabel(), item.getExtraFieldValue());
        addField(grid, gbc, row++, "Condition", item.getCondition().getDisplayName());
        addField(grid, gbc, row++, "Daily Rent", Theme.formatDailyRent(item.getDailyRent()));
        addField(grid, gbc, row++, "Late Fee", Theme.formatTk(item.getLateFeePerDay()) + " / day");
        addField(grid, gbc, row++, "Max Duration", item.getMaxBorrowDays() + " day(s)");
        addField(grid, gbc, row++, "Status", item.getStatus().getDisplayName());
        addField(grid, gbc, row++, "Owner", ownerText);

        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0.0;
        JLabel descLabel = new JLabel("Description:");
        descLabel.setFont(Theme.FONT_BODY_BOLD);
        descLabel.setForeground(Theme.TEXT_MUTED);
        grid.add(descLabel, gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        gbc.weighty = 1.0;
        gbc.fill = GridBagConstraints.BOTH;
        JTextArea descArea = new JTextArea(item.getDescription());
        descArea.setEditable(false);
        descArea.setLineWrap(true);
        descArea.setWrapStyleWord(true);
        descArea.setFont(Theme.FONT_BODY);
        descArea.setBackground(Theme.BG_APP);
        descArea.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        grid.add(new JScrollPane(descArea), gbc);

        root.add(grid, BorderLayout.CENTER);

        JPanel footer = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 0, 0));
        footer.setBackground(Theme.BG_CARD);
        JButton closeBtn = new JButton("Close");
        Theme.styleSecondaryButton(closeBtn);
        closeBtn.addActionListener(e -> dispose());
        footer.add(closeBtn);
        root.add(footer, BorderLayout.SOUTH);

        getRootPane().setDefaultButton(closeBtn);
        Theme.bindEscapeToClose(this);
        setContentPane(root);
    }

    private static void addField(JPanel panel, GridBagConstraints gbc, int row, String label, String value) {
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0.0;
        gbc.weighty = 0.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        JLabel k = new JLabel(label + ":");
        k.setFont(Theme.FONT_BODY_BOLD);
        k.setForeground(Theme.TEXT_MUTED);
        panel.add(k, gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        JLabel v = new JLabel(value);
        v.setFont(Theme.FONT_BODY);
        v.setForeground(Theme.TEXT_PRIMARY);
        panel.add(v, gbc);
    }
}
