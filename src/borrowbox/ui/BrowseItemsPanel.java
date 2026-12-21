package borrowbox.ui;

import borrowbox.model.Item;
import borrowbox.model.ItemCategory;
import borrowbox.model.ItemStatus;
import borrowbox.model.Student;
import borrowbox.model.User;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.table.DefaultTableModel;

/**
 * Student catalog browser supporting name search, category filter, availability filter,
 * owner rating display, item inspection, and borrow request creation.
 */
public final class BrowseItemsPanel extends JPanel implements Refreshable {
    private static final long serialVersionUID = 1L;

    private final transient AppContext context;
    private final JTextField searchField = new JTextField(20);
    private final JComboBox<Object> categoryCombo = new JComboBox<>();
    private final JCheckBox availableOnlyCheck = new JCheckBox("Available only");
    private final DefaultTableModel tableModel;
    private final JTable table;
    private final JButton detailsBtn = new JButton("View Details");
    private final JButton requestBtn = new JButton("Request to Borrow");

    private ArrayList<Item> displayedItems = new ArrayList<>();

    public BrowseItemsPanel(AppContext context) {
        this.context = context;
        setLayout(new BorderLayout(0, 14));
        setBackground(Theme.BG_APP);
        setBorder(BorderFactory.createEmptyBorder(18, 20, 18, 20));

        // Top filter card
        JPanel filterCard = Theme.createCardPanel();
        filterCard.setLayout(new FlowLayout(FlowLayout.LEFT, 10, 4));

        JLabel searchLbl = new JLabel("Search Name:");
        searchLbl.setFont(Theme.FONT_BODY_BOLD);
        searchField.setBorder(Theme.createInputBorder());

        categoryCombo.addItem("All Categories");
        for (ItemCategory cat : ItemCategory.values()) {
            categoryCombo.addItem(cat);
        }

        availableOnlyCheck.setBackground(Theme.BG_CARD);
        availableOnlyCheck.setFont(Theme.FONT_BODY);

        JButton searchBtn = new JButton("Search");
        Theme.stylePrimaryButton(searchBtn);
        JButton resetBtn = new JButton("Reset");
        Theme.styleSecondaryButton(resetBtn);

        filterCard.add(searchLbl);
        filterCard.add(searchField);
        filterCard.add(new JLabel("Category:"));
        filterCard.add(categoryCombo);
        filterCard.add(availableOnlyCheck);
        filterCard.add(searchBtn);
        filterCard.add(resetBtn);
        add(filterCard, BorderLayout.NORTH);

        // Center table
        tableModel = Theme.createReadOnlyTableModel(
                "ID", "Item Name", "Category", "Details", "Condition", "Rent / Day", "Max Days", "Owner (Rating)", "Status");
        table = new JTable(tableModel);
        Theme.styleTable(table);
        table.getColumnModel().getColumn(0).setPreferredWidth(78);
        table.getColumnModel().getColumn(1).setPreferredWidth(205);
        table.getColumnModel().getColumn(2).setPreferredWidth(105);
        table.getColumnModel().getColumn(3).setPreferredWidth(175);
        table.getColumnModel().getColumn(4).setPreferredWidth(78);
        table.getColumnModel().getColumn(5).setPreferredWidth(88);
        table.getColumnModel().getColumn(6).setPreferredWidth(76);
        table.getColumnModel().getColumn(7).setPreferredWidth(185);
        table.getColumnModel().getColumn(8).setPreferredWidth(85);

        JPanel tableCard = Theme.createCardPanel();
        tableCard.setLayout(new BorderLayout(0, 10));
        tableCard.add(new JScrollPane(table), BorderLayout.CENTER);

        // Action bar
        JPanel actions = new JPanel(new BorderLayout());
        actions.setBackground(Theme.BG_CARD);

        JLabel hint = new JLabel("Tip: Double-click any row to inspect full details and late fine rate.");
        hint.setFont(Theme.FONT_SMALL);
        hint.setForeground(Theme.TEXT_MUTED);
        actions.add(hint, BorderLayout.WEST);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setBackground(Theme.BG_CARD);
        Theme.styleSecondaryButton(detailsBtn);
        Theme.stylePrimaryButton(requestBtn);
        buttons.add(detailsBtn);
        buttons.add(requestBtn);
        actions.add(buttons, BorderLayout.EAST);

        tableCard.add(actions, BorderLayout.SOUTH);
        add(tableCard, BorderLayout.CENTER);

        // Listeners
        searchBtn.addActionListener(e -> loadTableData());
        searchField.addActionListener(e -> loadTableData());
        categoryCombo.addActionListener(e -> loadTableData());
        availableOnlyCheck.addActionListener(e -> loadTableData());
        resetBtn.addActionListener(e -> {
            searchField.setText("");
            categoryCombo.setSelectedIndex(0);
            availableOnlyCheck.setSelected(false);
            loadTableData();
        });

        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateActionButtons();
            }
        });
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && table.getSelectedRow() >= 0) {
                    openSelectedDetails();
                }
            }
        });

        detailsBtn.addActionListener(e -> openSelectedDetails());
        requestBtn.addActionListener(e -> openBorrowDialog());
        updateActionButtons();
    }

    @Override
    public void refreshData() {
        loadTableData();
    }

    private void loadTableData() {
        Item prevSelected = getSelectedItem();
        String prevId = prevSelected == null ? null : prevSelected.getItemId();

        String query = searchField.getText();
        Object catSelection = categoryCombo.getSelectedItem();
        ItemCategory category = (catSelection instanceof ItemCategory) ? (ItemCategory) catSelection : null;
        boolean availableOnly = availableOnlyCheck.isSelected();

        if (category == null && !availableOnly) {
            displayedItems = context.getItemService().search(query);
        } else {
            displayedItems = context.getItemService().search(query, category, availableOnly);
        }

        tableModel.setRowCount(0);
        int restoreRow = -1;
        for (int i = 0; i < displayedItems.size(); i++) {
            Item item = displayedItems.get(i);
            if (item.getItemId().equals(prevId)) {
                restoreRow = i;
            }
            Student owner = context.getAuthService().findStudentById(item.getOwnerId());
            String ownerDisplay = owner == null
                    ? item.getOwnerId()
                    : owner.getName() + " (" + owner.getFormattedRatingSummary() + ")";
            tableModel.addRow(new Object[]{
                    item.getItemId(),
                    item.getName(),
                    item.getCategory().getDisplayName(),
                    item.getExtraDetails(),
                    item.getCondition().getDisplayName(),
                    Theme.formatDailyRent(item.getDailyRent()),
                    item.getMaxBorrowDays() + "d",
                    ownerDisplay,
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
        if (row < 0 || row >= displayedItems.size()) {
            return null;
        }
        return displayedItems.get(row);
    }

    private void updateActionButtons() {
        Item selected = getSelectedItem();
        User current = context.getAuthService().getCurrentUser();
        detailsBtn.setEnabled(selected != null);
        boolean canBorrow = selected != null
                && current != null
                && !current.isAdmin()
                && selected.getStatus() == ItemStatus.AVAILABLE
                && !selected.getOwnerId().equals(current.getUserId());
        requestBtn.setEnabled(canBorrow);
    }

    private void openSelectedDetails() {
        Item selected = getSelectedItem();
        if (selected == null) {
            return;
        }
        Frame ownerFrame = (Frame) SwingUtilities.getWindowAncestor(this);
        new ItemDetailsDialog(ownerFrame, context, selected).setVisible(true);
    }

    private void openBorrowDialog() {
        Item selected = getSelectedItem();
        Student borrower = Student.fromUser(context.getAuthService().getCurrentUser());
        if (selected == null || borrower == null) {
            return;
        }
        Frame ownerFrame = (Frame) SwingUtilities.getWindowAncestor(this);
        BorrowRequestDialog dialog = new BorrowRequestDialog(ownerFrame, context, selected, borrower);
        dialog.setVisible(true);
        loadTableData();
        context.notifyStateChanged();
    }
}
