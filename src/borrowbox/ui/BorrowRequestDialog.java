package borrowbox.ui;

import borrowbox.exception.BorrowBoxException;
import borrowbox.model.Item;
import borrowbox.model.Student;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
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
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

/**
 * Modal dialog allowing a student to pick borrow days (1..max), enter a required pickup spot
 * and optional message, preview total rent against available funds, and submit a request.
 */
public final class BorrowRequestDialog extends JDialog {
    private static final long serialVersionUID = 1L;

    private final transient AppContext context;
    private final Item item;
    private final transient Student borrower;
    private boolean submitted = false;

    private final JTextField daysField = new JTextField("1", 6);
    private final JTextField pickupSpotField = new JTextField(22);
    private final JTextArea messageArea = new JTextArea(3, 22);
    private final JLabel availableValueLabel = new JLabel();
    private final JLabel totalRentValueLabel = new JLabel();

    public BorrowRequestDialog(Frame ownerFrame, AppContext context, Item item, Student borrower) {
        super(ownerFrame, "Request to Borrow - " + item.getName(), true);
        this.context = context;
        this.item = item;
        this.borrower = borrower;

        setSize(515, 505);
        setLocationRelativeTo(ownerFrame);
        setResizable(false);

        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBackground(Theme.BG_CARD);
        root.setBorder(BorderFactory.createEmptyBorder(18, 20, 16, 20));

        JLabel title = new JLabel("Confirm Borrow Request");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.TEXT_PRIMARY);
        root.add(title, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Theme.BG_CARD);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 4, 6, 8);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;

        Student owner = context.getAuthService().findStudentById(item.getOwnerId());
        String ownerLabel = owner == null
                ? item.getOwnerId()
                : owner.getName() + " (" + owner.getFormattedRatingSummary() + ")";

        int row = 0;
        addInfoRow(form, gbc, row++, "Item:", item.getName() + " [" + item.getCategory().getDisplayName() + "]");
        addInfoRow(form, gbc, row++, "Owner:", ownerLabel);
        addInfoRow(form, gbc, row++, "Daily Rent:", Theme.formatDailyRent(item.getDailyRent()));
        addInfoRow(form, gbc, row++, "Late Fine Rate:", Theme.formatTk(item.getLateFeePerDay()) + " / late day");
        addInfoRow(form, gbc, row++, "Allowed Days:", "1 to " + item.getMaxBorrowDays() + " day(s)");

        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0.0;
        JLabel availLbl = new JLabel("Available Balance:");
        availLbl.setFont(Theme.FONT_BODY_BOLD);
        availLbl.setForeground(Theme.TEXT_MUTED);
        form.add(availLbl, gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        availableValueLabel.setFont(Theme.FONT_BODY_BOLD);
        availableValueLabel.setForeground(Theme.TEXT_PRIMARY);
        form.add(availableValueLabel, gbc);
        row++;

        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0.0;
        JLabel daysLabel = new JLabel("Borrow Days:");
        daysLabel.setFont(Theme.FONT_BODY_BOLD);
        form.add(daysLabel, gbc);

        JPanel daysControl = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        daysControl.setBackground(Theme.BG_CARD);
        JButton minusBtn = new JButton("-");
        Theme.styleSecondaryButton(minusBtn);
        daysField.setBorder(Theme.createInputBorder());
        daysField.setHorizontalAlignment(JTextField.CENTER);
        JButton plusBtn = new JButton("+");
        Theme.styleSecondaryButton(plusBtn);
        minusBtn.addActionListener(e -> stepDays(-1));
        plusBtn.addActionListener(e -> stepDays(1));
        daysControl.add(minusBtn);
        daysControl.add(daysField);
        daysControl.add(plusBtn);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        form.add(daysControl, gbc);
        row++;

        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0.0;
        JLabel totalLabel = new JLabel("Total Rent:");
        totalLabel.setFont(Theme.FONT_BODY_BOLD);
        form.add(totalLabel, gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        totalRentValueLabel.setFont(Theme.FONT_SECTION);
        totalRentValueLabel.setForeground(Theme.PRIMARY);
        form.add(totalRentValueLabel, gbc);
        row++;

        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0.0;
        JLabel pickupLbl = new JLabel("Pickup Spot:*");
        pickupLbl.setFont(Theme.FONT_BODY_BOLD);
        form.add(pickupLbl, gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        pickupSpotField.setBorder(Theme.createInputBorder());
        form.add(pickupSpotField, gbc);
        row++;

        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0.0;
        gbc.anchor = GridBagConstraints.NORTHWEST;
        JLabel msgLbl = new JLabel("Message (optional):");
        msgLbl.setFont(Theme.FONT_BODY_BOLD);
        form.add(msgLbl, gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        gbc.weighty = 1.0;
        gbc.fill = GridBagConstraints.BOTH;
        messageArea.setLineWrap(true);
        messageArea.setWrapStyleWord(true);
        messageArea.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        form.add(new JScrollPane(messageArea), gbc);
        row++;

        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.gridwidth = 2;
        gbc.weighty = 0.0;
        gbc.fill = GridBagConstraints.HORIZONTAL;
        JLabel escrowNote = new JLabel("<html>Requesting deducts nothing. Rent is held on approval; phone numbers unlock only while the loan is active.</html>");
        escrowNote.setFont(Theme.FONT_SMALL);
        escrowNote.setForeground(Theme.TEXT_MUTED);
        form.add(escrowNote, gbc);

        daysField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                updateTotalPreview();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                updateTotalPreview();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                updateTotalPreview();
            }
        });
        refreshBalanceDisplay();
        updateTotalPreview();

        root.add(form, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        footer.setBackground(Theme.BG_CARD);
        JButton cancelBtn = new JButton("Cancel");
        Theme.styleSecondaryButton(cancelBtn);
        cancelBtn.addActionListener(e -> dispose());

        JButton confirmBtn = new JButton("Confirm Request");
        Theme.stylePrimaryButton(confirmBtn);
        confirmBtn.addActionListener(e -> onConfirm());

        footer.add(cancelBtn);
        footer.add(confirmBtn);
        root.add(footer, BorderLayout.SOUTH);

        getRootPane().setDefaultButton(confirmBtn);
        Theme.bindEscapeToClose(this);
        setContentPane(root);
        javax.swing.SwingUtilities.invokeLater(daysField::requestFocusInWindow);
    }

    public boolean isSubmitted() {
        return submitted;
    }

    private void refreshBalanceDisplay() {
        availableValueLabel.setText(
                Theme.formatTk(borrower.getAvailableBalance())
                        + " (Wallet: " + Theme.formatTk(borrower.getBalance())
                        + ", Held: " + Theme.formatTk(borrower.getHeldAmount()) + ")");
    }

    private void stepDays(int delta) {
        int current = 1;
        try {
            current = Integer.parseInt(daysField.getText().trim());
        } catch (NumberFormatException ignored) {
            current = 1;
        }
        int next = Math.max(1, Math.min(item.getMaxBorrowDays(), current + delta));
        daysField.setText(String.valueOf(next));
    }

    private void updateTotalPreview() {
        String raw = daysField.getText().trim();
        try {
            int days = Integer.parseInt(raw);
            if (days < 1 || days > item.getMaxBorrowDays()) {
                totalRentValueLabel.setText("Enter 1 to " + item.getMaxBorrowDays() + " days");
                totalRentValueLabel.setForeground(Theme.DANGER);
            } else {
                long total = (long) days * item.getDailyRent();
                if (item.isFree()) {
                    totalRentValueLabel.setText("Tk 0 (Free)");
                    totalRentValueLabel.setForeground(Theme.PRIMARY);
                } else if (borrower.getAvailableBalance() < total) {
                    totalRentValueLabel.setText("Tk " + total + " (Short by Tk " + (total - borrower.getAvailableBalance()) + ")");
                    totalRentValueLabel.setForeground(Theme.DANGER);
                } else {
                    totalRentValueLabel.setText("Tk " + total + " (Held on approval)");
                    totalRentValueLabel.setForeground(Theme.PRIMARY);
                }
            }
        } catch (NumberFormatException ex) {
            totalRentValueLabel.setText("Enter a valid whole number");
            totalRentValueLabel.setForeground(Theme.DANGER);
        }
    }

    private void onConfirm() {
        int unpaidDue = context.getBorrowService().getTotalUnpaidDue(borrower.getUserId());
        if (unpaidDue > 0) {
            if (context.canOpenDepositDialog()) {
                boolean topUpNow = Theme.confirm(
                        this,
                        "You have an unpaid late-fine due of " + Theme.formatTk(unpaidDue) + ".\n"
                                + "Top up your wallet to clear dues before requesting another item.\n\n"
                                + "Open Top Up now?",
                        "Unpaid Due");
                if (topUpNow) {
                    context.openDepositDialog((Frame) getOwner());
                    refreshBalanceDisplay();
                    updateTotalPreview();
                }
            } else {
                Theme.showError(this,
                        "You have an unpaid due of " + Theme.formatTk(unpaidDue) + ". Top up to clear it first.");
            }
            if (context.getBorrowService().getTotalUnpaidDue(borrower.getUserId()) > 0) {
                return;
            }
        }

        int days;
        try {
            days = Integer.parseInt(daysField.getText().trim());
        } catch (NumberFormatException ex) {
            Theme.showError(this, "Please enter a valid number of borrow days.");
            return;
        }
        if (days < 1 || days > item.getMaxBorrowDays()) {
            Theme.showError(this, "Borrow days must be between 1 and " + item.getMaxBorrowDays() + ".");
            return;
        }
        String pickupSpot = pickupSpotField.getText().trim();
        if (pickupSpot.isEmpty()) {
            Theme.showError(this, "Please enter a pickup spot.");
            return;
        }
        String message = messageArea.getText().trim();

        long totalRent = (long) days * item.getDailyRent();
        if (totalRent > 0 && borrower.getAvailableBalance() < totalRent) {
            if (context.canOpenDepositDialog()) {
                boolean depositNow = Theme.confirm(
                        this,
                        "Total rent is Tk " + totalRent + ", but your available balance is only "
                                + Theme.formatTk(borrower.getAvailableBalance()) + ".\n\n"
                                + "Would you like to top up your wallet now?",
                        "Insufficient Available Balance");
                if (depositNow) {
                    context.openDepositDialog((Frame) getOwner());
                    refreshBalanceDisplay();
                    updateTotalPreview();
                }
            } else {
                Theme.showError(this,
                        "Insufficient available balance. Required rent: Tk " + totalRent
                                + ", Available: Tk " + borrower.getAvailableBalance() + ".");
            }
            if (borrower.getAvailableBalance() < totalRent) {
                Theme.showError(this,
                        "Available balance (" + Theme.formatTk(borrower.getAvailableBalance())
                                + ") is still below required rent (" + Theme.formatTk((int) totalRent) + ").");
                return;
            }
        }

        try {
            context.getBorrowService().requestBorrow(borrower, item.getItemId(), days, pickupSpot, message);
            submitted = true;
            context.notifyStateChanged();
            Theme.showInfo(this,
                    "Borrow request sent for " + item.getName() + " (" + days + " day(s)).\n"
                            + "Pickup spot: " + pickupSpot + "\n"
                            + (totalRent == 0
                                    ? "This item is free."
                                    : Theme.formatTk((int) totalRent) + " will be held if the owner approves."));
            dispose();
        } catch (BorrowBoxException ex) {
            Theme.showError(this, ex.getMessage());
        }
    }

    private static void addInfoRow(JPanel panel, GridBagConstraints gbc, int row, String label, String value) {
        gbc.gridx = 0;
        gbc.gridy = row;
        gbc.weightx = 0.0;
        JLabel k = new JLabel(label);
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
