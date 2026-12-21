package borrowbox.ui;

import borrowbox.exception.BorrowBoxException;
import borrowbox.model.Item;
import borrowbox.model.ItemCategory;
import borrowbox.model.ItemCondition;
import borrowbox.model.Student;
import borrowbox.model.User;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;

/**
 * Modal dialog for creating a new item listing (free) or editing an existing non-borrowed item.
 */
public final class ItemDialog extends JDialog {
    private static final long serialVersionUID = 1L;

    private final transient AppContext context;
    private final Item existingItem;
    private boolean saved = false;

    private final JLabel subLabel = new JLabel();
    private final JTextField nameField = new JTextField(22);
    private final JComboBox<ItemCategory> categoryCombo = new JComboBox<>(ItemCategory.values());
    private final JLabel extraFieldLabel = new JLabel("Author:");
    private final JTextField extraField = new JTextField(22);
    private final JComboBox<ItemCondition> conditionCombo = new JComboBox<>(ItemCondition.values());
    private final JTextField dailyRentField = new JTextField(10);
    private final JTextField maxDaysField = new JTextField(10);
    private final JTextArea descriptionArea = new JTextArea(4, 22);

    public ItemDialog(Frame ownerFrame, AppContext context, Item existingItem) {
        super(ownerFrame, existingItem == null ? "List New Item" : "Edit Item - " + existingItem.getItemId(), true);
        this.context = context;
        this.existingItem = existingItem;

        setSize(500, 505);
        setLocationRelativeTo(ownerFrame);
        setResizable(false);

        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBackground(Theme.BG_CARD);
        root.setBorder(BorderFactory.createEmptyBorder(18, 20, 16, 20));

        JPanel top = new JPanel(new BorderLayout(0, 4));
        top.setBackground(Theme.BG_CARD);
        JLabel header = new JLabel(existingItem == null ? "Add Item for Lending" : "Edit Item Listing");
        header.setFont(Theme.FONT_TITLE);
        header.setForeground(Theme.TEXT_PRIMARY);
        updateBalanceSubtitle();
        subLabel.setFont(Theme.FONT_SMALL);
        subLabel.setForeground(Theme.TEXT_MUTED);
        top.add(header, BorderLayout.NORTH);
        top.add(subLabel, BorderLayout.SOUTH);
        root.add(top, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Theme.BG_CARD);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 4, 6, 8);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;

        nameField.setBorder(Theme.createInputBorder());
        extraField.setBorder(Theme.createInputBorder());
        dailyRentField.setBorder(Theme.createInputBorder());
        maxDaysField.setBorder(Theme.createInputBorder());
        descriptionArea.setLineWrap(true);
        descriptionArea.setWrapStyleWord(true);
        descriptionArea.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));

        int row = 0;
        addRow(form, gbc, row++, "Item Name:", nameField);
        addRow(form, gbc, row++, "Category:", categoryCombo);

        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0.0;
        extraFieldLabel.setFont(Theme.FONT_BODY_BOLD);
        extraFieldLabel.setForeground(Theme.TEXT_PRIMARY);
        form.add(extraFieldLabel, gbc);
        gbc.gridx = 1;
        gbc.weightx = 1.0;
        form.add(extraField, gbc);
        row++;

        addRow(form, gbc, row++, "Condition:", conditionCombo);
        addRow(form, gbc, row++, "Daily Rent (Tk, 0 = Free):", dailyRentField);
        addRow(form, gbc, row++, "Max Borrow Days:", maxDaysField);

        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0.0;
        gbc.anchor = GridBagConstraints.NORTHWEST;
        JLabel descLabel = new JLabel("Description:");
        descLabel.setFont(Theme.FONT_BODY_BOLD);
        form.add(descLabel, gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        gbc.weighty = 1.0;
        gbc.fill = GridBagConstraints.BOTH;
        form.add(new JScrollPane(descriptionArea), gbc);

        categoryCombo.addActionListener(e -> updateExtraFieldLabel());

        if (existingItem != null) {
            nameField.setText(existingItem.getName());
            categoryCombo.setSelectedItem(existingItem.getCategory());
            categoryCombo.setEnabled(false);
            extraFieldLabel.setText(existingItem.getExtraFieldLabel() + ":");
            extraField.setText(existingItem.getExtraFieldValue());
            conditionCombo.setSelectedItem(existingItem.getCondition());
            dailyRentField.setText(String.valueOf(existingItem.getDailyRent()));
            maxDaysField.setText(String.valueOf(existingItem.getMaxBorrowDays()));
            descriptionArea.setText(existingItem.getDescription());
        } else {
            dailyRentField.setText("0");
            maxDaysField.setText("7");
            updateExtraFieldLabel();
        }

        root.add(form, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        footer.setBackground(Theme.BG_CARD);
        JButton cancelBtn = new JButton("Cancel");
        Theme.styleSecondaryButton(cancelBtn);
        cancelBtn.addActionListener(e -> dispose());

        JButton saveBtn = new JButton(existingItem == null ? "Publish Item" : "Save Changes");
        Theme.stylePrimaryButton(saveBtn);
        saveBtn.addActionListener(e -> onSave());

        footer.add(cancelBtn);
        footer.add(saveBtn);
        root.add(footer, BorderLayout.SOUTH);

        getRootPane().setDefaultButton(saveBtn);
        Theme.bindEscapeToClose(this);
        setContentPane(root);
        javax.swing.SwingUtilities.invokeLater(nameField::requestFocusInWindow);
    }

    private void updateBalanceSubtitle() {
        if (existingItem != null) {
            subLabel.setText("Editing an existing listing is free.");
        } else {
            subLabel.setText("Listing a new item is free. A 10% platform fee applies to completed rent.");
        }
    }

    public boolean isSaved() {
        return saved;
    }

    private void updateExtraFieldLabel() {
        ItemCategory selected = (ItemCategory) categoryCombo.getSelectedItem();
        if (selected != null) {
            extraFieldLabel.setText(selected.getExtraFieldLabel() + ":");
        }
    }

    private void onSave() {
        String name = nameField.getText().trim();
        String extra = extraField.getText().trim();
        String description = descriptionArea.getText().trim();
        String rentRaw = dailyRentField.getText().trim();
        String daysRaw = maxDaysField.getText().trim();

        if (name.isEmpty()) {
            Theme.showError(this, "Please enter an item name.");
            return;
        }
        if (extra.isEmpty()) {
            Theme.showError(this, "Please fill in " + extraFieldLabel.getText().replace(":", "") + ".");
            return;
        }
        if (description.isEmpty()) {
            Theme.showError(this, "Please enter a brief item description.");
            return;
        }

        int dailyRent;
        try {
            dailyRent = Integer.parseInt(rentRaw);
        } catch (NumberFormatException ex) {
            Theme.showError(this, "Daily rent must be a valid whole number (e.g., 0 or 20).");
            return;
        }
        if (dailyRent < 0) {
            Theme.showError(this, "Daily rent cannot be negative.");
            return;
        }

        int maxDays;
        try {
            maxDays = Integer.parseInt(daysRaw);
        } catch (NumberFormatException ex) {
            Theme.showError(this, "Maximum borrow days must be a valid whole number.");
            return;
        }
        if (maxDays < 1) {
            Theme.showError(this, "Maximum borrow days must be at least 1.");
            return;
        }

        ItemCategory category = (ItemCategory) categoryCombo.getSelectedItem();
        ItemCondition condition = (ItemCondition) conditionCombo.getSelectedItem();
        User currentUser = context.getAuthService().getCurrentUser();

        try {
            if (existingItem != null) {
                context.getItemService().updateItem(
                        currentUser, existingItem.getItemId(),
                        name, description, condition, dailyRent, maxDays, extra);
                saved = true;
                context.notifyStateChanged();
                dispose();
                return;
            }

            Student student = Student.fromUser(currentUser);
            if (student == null) {
                Theme.showError(this, "Only students can publish item posts.");
                return;
            }
            context.getItemService().addItem(
                    student, name, category, description, condition, dailyRent, maxDays, extra);
            saved = true;
            context.notifyStateChanged();
            Theme.showInfo(this, "Item listed successfully! (Posting is free.)");
            dispose();
        } catch (BorrowBoxException ex) {
            Theme.showError(this, ex.getMessage());
        }
    }

    private static void addRow(JPanel panel, GridBagConstraints gbc, int row, String label, java.awt.Component field) {
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0.0;
        gbc.weighty = 0.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        JLabel lbl = new JLabel(label);
        lbl.setFont(Theme.FONT_BODY_BOLD);
        lbl.setForeground(Theme.TEXT_PRIMARY);
        panel.add(lbl, gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        panel.add(field, gbc);
    }
}
