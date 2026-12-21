package borrowbox.ui;

import borrowbox.exception.BorrowBoxException;
import borrowbox.model.Item;
import borrowbox.model.ItemStatus;
import borrowbox.model.Student;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.ArrayList;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

/**
 * Admin page displaying all campus listings and allowing removal of non-borrowed inappropriate items.
 */
public final class AdminItemsPanel extends JPanel implements Refreshable {
    private static final long serialVersionUID = 1L;

    private final transient AppContext context;
    private final DefaultTableModel tableModel;
    private final JTable table;
    private final JButton removeListingBtn = new JButton("Remove Inappropriate Listing");
    private final JLabel summaryLabel = new JLabel();

    private ArrayList<Item> allItems = new ArrayList<>();

    public AdminItemsPanel(AppContext context) {
        this.context = context;
        setLayout(new BorderLayout(0, 14));
        setBackground(Theme.BG_APP);
        setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));

        JPanel topCard = Theme.createCardPanel();
        topCard.setLayout(new BorderLayout());
        JLabel title = new JLabel("All Campus Items");
        title.setFont(Theme.FONT_SECTION);
        summaryLabel.setFont(Theme.FONT_BODY_BOLD);
        summaryLabel.setForeground(Theme.TEXT_MUTED);
        topCard.add(title, BorderLayout.WEST);
        topCard.add(summaryLabel, BorderLayout.EAST);
        add(topCard, BorderLayout.NORTH);

        tableModel = Theme.createReadOnlyTableModel(
                "Item ID", "Name", "Category", "Details", "Condition", "Rent / Day", "Late Fee/Day", "Owner", "Status");
        table = new JTable(tableModel);
        Theme.styleTable(table);
        table.getColumnModel().getColumn(0).setPreferredWidth(78);
        table.getColumnModel().getColumn(1).setPreferredWidth(195);
        table.getColumnModel().getColumn(2).setPreferredWidth(105);
        table.getColumnModel().getColumn(3).setPreferredWidth(180);
        table.getColumnModel().getColumn(4).setPreferredWidth(78);
        table.getColumnModel().getColumn(5).setPreferredWidth(84);
        table.getColumnModel().getColumn(6).setPreferredWidth(88);
        table.getColumnModel().getColumn(7).setPreferredWidth(160);
        table.getColumnModel().getColumn(8).setPreferredWidth(82);

        JPanel centerCard = Theme.createCardPanel();
        centerCard.setLayout(new BorderLayout(0, 10));
        centerCard.add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout());
        footer.setBackground(Theme.BG_CARD);
        JLabel note = new JLabel("Items currently on loan cannot be removed until returned.");
        note.setFont(Theme.FONT_SMALL);
        note.setForeground(Theme.TEXT_MUTED);
        footer.add(note, BorderLayout.WEST);

        JPanel btnBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 0));
        btnBar.setBackground(Theme.BG_CARD);
        Theme.styleDangerButton(removeListingBtn);
        btnBar.add(removeListingBtn);
        footer.add(btnBar, BorderLayout.EAST);

        centerCard.add(footer, BorderLayout.SOUTH);
        add(centerCard, BorderLayout.CENTER);

        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateButtonState();
            }
        });
        removeListingBtn.addActionListener(e -> onRemoveListing());
        updateButtonState();
    }

    @Override
    public void refreshData() {
        Item prevSelected = getSelectedItem();
        String prevId = prevSelected == null ? null : prevSelected.getItemId();

        allItems = context.getItemService().getAllItems();
        summaryLabel.setText("Total Items: " + allItems.size());
        tableModel.setRowCount(0);
        int restoreRow = -1;
        for (int i = 0; i < allItems.size(); i++) {
            Item item = allItems.get(i);
            if (item.getItemId().equals(prevId)) {
                restoreRow = i;
            }
            Student owner = context.getAuthService().findStudentById(item.getOwnerId());
            String ownerDisplay = owner == null
                    ? item.getOwnerId()
                    : owner.getName() + " (" + owner.getUserId() + ")";
            tableModel.addRow(new Object[]{
                    item.getItemId(),
                    item.getName(),
                    item.getCategory().getDisplayName(),
                    item.getExtraDetails(),
                    item.getCondition().getDisplayName(),
                    Theme.formatDailyRent(item.getDailyRent()),
                    Theme.formatTk(item.getLateFeePerDay()),
                    ownerDisplay,
                    item.getStatus().getDisplayName()
            });
        }
        if (restoreRow >= 0) {
            table.setRowSelectionInterval(restoreRow, restoreRow);
        }
        updateButtonState();
    }

    private Item getSelectedItem() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= allItems.size()) {
            return null;
        }
        return allItems.get(row);
    }

    private void updateButtonState() {
        Item selected = getSelectedItem();
        boolean canRemove = selected != null
                && selected.getStatus() != ItemStatus.BORROWED
                && selected.getStatus() != ItemStatus.UNLISTED;
        removeListingBtn.setEnabled(canRemove);
    }

    private void onRemoveListing() {
        Item selected = getSelectedItem();
        if (selected == null) {
            return;
        }
        boolean confirmed = Theme.confirm(
                this,
                "Remove listing '" + selected.getName() + "' (" + selected.getItemId() + ")?\n"
                        + "It will be unlisted from Browse Items and any pending requests will be rejected.",
                "Remove Inappropriate Listing");
        if (!confirmed) {
            return;
        }
        try {
            context.getItemService().unlistItem(context.getAuthService().getCurrentUser(), selected.getItemId());
            refreshData();
            Theme.showInfo(this, "Listing removed (marked Unlisted) and pending requests rejected.");
        } catch (BorrowBoxException ex) {
            Theme.showError(this, ex.getMessage());
        }
    }
}
