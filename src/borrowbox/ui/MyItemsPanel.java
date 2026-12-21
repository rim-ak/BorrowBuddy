package borrowbox.ui;

import borrowbox.exception.BorrowBoxException;
import borrowbox.model.Item;
import borrowbox.model.ItemStatus;
import borrowbox.model.User;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Frame;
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
 * Displays items owned by the logged-in student with Add, Edit, Unlist, and Relist actions.
 */
public final class MyItemsPanel extends JPanel implements Refreshable {
    private static final long serialVersionUID = 1L;

    private final transient AppContext context;
    private final DefaultTableModel tableModel;
    private final JTable table;
    private final JButton addBtn = new JButton("Add Item");
    private final JButton editBtn = new JButton("Edit Item");
    private final JButton unlistBtn = new JButton("Unlist Item");
    private final JButton relistBtn = new JButton("Relist Item");

    private ArrayList<Item> ownedItems = new ArrayList<>();

    public MyItemsPanel(AppContext context) {
        this.context = context;
        setLayout(new BorderLayout(0, 14));
        setBackground(Theme.BG_APP);
        setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));

        JPanel topCard = Theme.createCardPanel();
        topCard.setLayout(new BorderLayout(0, 4));
        JLabel title = new JLabel("My Listed Items");
        title.setFont(Theme.FONT_SECTION);
        title.setForeground(Theme.TEXT_PRIMARY);
        JLabel note = new JLabel("Posting and editing items are free. A 10% platform fee applies to completed rent; borrowed items cannot be edited.");
        note.setFont(Theme.FONT_SMALL);
        note.setForeground(Theme.TEXT_MUTED);
        topCard.add(title, BorderLayout.NORTH);
        topCard.add(note, BorderLayout.SOUTH);
        add(topCard, BorderLayout.NORTH);

        tableModel = Theme.createReadOnlyTableModel(
                "ID", "Item Name", "Category", "Details", "Condition", "Daily Rent", "Late Fee/Day", "Max Days", "Status");
        table = new JTable(tableModel);
        Theme.styleTable(table);
        table.getColumnModel().getColumn(0).setPreferredWidth(75);
        table.getColumnModel().getColumn(1).setPreferredWidth(210);
        table.getColumnModel().getColumn(2).setPreferredWidth(105);
        table.getColumnModel().getColumn(3).setPreferredWidth(180);
        table.getColumnModel().getColumn(4).setPreferredWidth(85);
        table.getColumnModel().getColumn(5).setPreferredWidth(90);
        table.getColumnModel().getColumn(6).setPreferredWidth(90);
        table.getColumnModel().getColumn(7).setPreferredWidth(70);
        table.getColumnModel().getColumn(8).setPreferredWidth(85);

        JPanel centerCard = Theme.createCardPanel();
        centerCard.setLayout(new BorderLayout(0, 10));
        centerCard.add(new JScrollPane(table), BorderLayout.CENTER);

        JPanel actionBar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        actionBar.setBackground(Theme.BG_CARD);
        Theme.stylePrimaryButton(addBtn);
        Theme.styleSecondaryButton(editBtn);
        Theme.styleDangerButton(unlistBtn);
        Theme.styleSuccessButton(relistBtn);
        actionBar.add(addBtn);
        actionBar.add(editBtn);
        actionBar.add(unlistBtn);
        actionBar.add(relistBtn);
        centerCard.add(actionBar, BorderLayout.SOUTH);
        add(centerCard, BorderLayout.CENTER);

        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateActionButtons();
            }
        });
        addBtn.addActionListener(e -> onAddItem());
        editBtn.addActionListener(e -> onEditItem());
        unlistBtn.addActionListener(e -> onUnlistItem());
        relistBtn.addActionListener(e -> onRelistItem());
        updateActionButtons();
    }

    @Override
    public void refreshData() {
        Item prevSelected = getSelectedItem();
        String prevId = prevSelected == null ? null : prevSelected.getItemId();

        User current = context.getAuthService().getCurrentUser();
        ownedItems = current == null
                ? new ArrayList<>()
                : context.getItemService().getItemsByOwner(current.getUserId());

        tableModel.setRowCount(0);
        int restoreRow = -1;
        for (int i = 0; i < ownedItems.size(); i++) {
            Item item = ownedItems.get(i);
            if (item.getItemId().equals(prevId)) {
                restoreRow = i;
            }
            tableModel.addRow(new Object[]{
                    item.getItemId(),
                    item.getName(),
                    item.getCategory().getDisplayName(),
                    item.getExtraDetails(),
                    item.getCondition().getDisplayName(),
                    Theme.formatDailyRent(item.getDailyRent()),
                    Theme.formatTk(item.getLateFeePerDay()),
                    item.getMaxBorrowDays() + "d",
                    item.getStatus().getDisplayName()
            });
        }
        if (restoreRow >= 0) {
            table.setRowSelectionInterval(restoreRow, restoreRow);
        }
        updateActionButtons();
    }

    private Item getSelectedItem() {
        int row = table.getSelectedRow();
        if (row < 0 || row >= ownedItems.size()) {
            return null;
        }
        return ownedItems.get(row);
    }

    private void updateActionButtons() {
        Item selected = getSelectedItem();
        boolean notBorrowed = selected != null && selected.getStatus() != ItemStatus.BORROWED;
        editBtn.setEnabled(notBorrowed);
        unlistBtn.setEnabled(notBorrowed && selected.getStatus() != ItemStatus.UNLISTED);
        relistBtn.setEnabled(selected != null && selected.getStatus() == ItemStatus.UNLISTED);
    }

    private void onAddItem() {
        Frame ownerFrame = (Frame) SwingUtilities.getWindowAncestor(this);
        ItemDialog dialog = new ItemDialog(ownerFrame, context, null);
        dialog.setVisible(true);
        refreshData();
        context.notifyStateChanged();
    }

    private void onEditItem() {
        Item selected = getSelectedItem();
        if (selected == null) {
            return;
        }
        Frame ownerFrame = (Frame) SwingUtilities.getWindowAncestor(this);
        ItemDialog dialog = new ItemDialog(ownerFrame, context, selected);
        dialog.setVisible(true);
        if (dialog.isSaved()) {
            refreshData();
        }
    }

    private void onUnlistItem() {
        Item selected = getSelectedItem();
        if (selected == null) {
            return;
        }
        boolean confirmed = Theme.confirm(
                this,
                "Unlist '" + selected.getName() + "'?\n"
                        + "Pending borrow requests for this item will be rejected.",
                "Confirm Unlist");
        if (!confirmed) {
            return;
        }
        try {
            context.getItemService().unlistItem(context.getAuthService().getCurrentUser(), selected.getItemId());
            context.notifyStateChanged();
            refreshData();
            Theme.showInfo(this, "Item unlisted successfully.");
        } catch (BorrowBoxException ex) {
            Theme.showError(this, ex.getMessage());
        }
    }

    private void onRelistItem() {
        Item selected = getSelectedItem();
        if (selected == null) {
            return;
        }
        try {
            context.getItemService().relistItem(context.getAuthService().getCurrentUser(), selected.getItemId());
            context.notifyStateChanged();
            refreshData();
            Theme.showInfo(this, "Item is now available for borrowing again.");
        } catch (BorrowBoxException ex) {
            Theme.showError(this, ex.getMessage());
        }
    }
}
