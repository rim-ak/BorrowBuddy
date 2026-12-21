package borrowbox.ui;

import borrowbox.exception.BorrowBoxException;
import borrowbox.model.Student;
import borrowbox.service.WalletService;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

/**
 * Simple single-step modal top-up dialog: amount (1 to 100000), Top Up button,
 * and "Demo only, no real money" label. Automatically pays unpaid dues oldest-first.
 */
public final class DemoPayDialog extends JDialog {
    private static final long serialVersionUID = 1L;

    private static final Color HEADER_BG = new Color(30, 41, 59);
    private static final Color BADGE_BG = new Color(224, 242, 254);
    private static final Color BADGE_FG = new Color(3, 105, 161);

    private final transient AppContext context;
    private final transient Student student;
    private boolean succeeded = false;

    private final JTextField amountField = new JTextField(12);

    public DemoPayDialog(Frame ownerFrame, AppContext context, Student student) {
        super(ownerFrame, "Top Up Wallet", true);
        this.context = context;
        this.student = student;

        setSize(420, 265);
        setLocationRelativeTo(ownerFrame);
        setResizable(false);

        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.BG_CARD);
        root.add(buildHeader(), BorderLayout.NORTH);
        root.add(buildBody(), BorderLayout.CENTER);
        root.add(buildFooter(), BorderLayout.SOUTH);

        Theme.bindEscapeToClose(this);
        setContentPane(root);
        SwingUtilities.invokeLater(amountField::requestFocusInWindow);
    }

    public boolean isSucceeded() {
        return succeeded;
    }

    private JPanel buildHeader() {
        JPanel header = new JPanel(new BorderLayout(10, 0));
        header.setBackground(HEADER_BG);
        header.setBorder(BorderFactory.createEmptyBorder(14, 18, 14, 18));

        JLabel title = new JLabel("Top Up Wallet");
        title.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 18));
        title.setForeground(Color.WHITE);
        header.add(title, BorderLayout.WEST);

        JLabel demoBanner = new JLabel("Demo only, no real money");
        demoBanner.setFont(Theme.FONT_SMALL);
        demoBanner.setOpaque(true);
        demoBanner.setBackground(BADGE_BG);
        demoBanner.setForeground(BADGE_FG);
        demoBanner.setBorder(BorderFactory.createEmptyBorder(4, 8, 4, 8));
        header.add(demoBanner, BorderLayout.EAST);
        return header;
    }

    private JPanel buildBody() {
        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Theme.BG_CARD);
        form.setBorder(BorderFactory.createEmptyBorder(18, 20, 12, 20));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 4, 6, 6);
        gbc.anchor = GridBagConstraints.WEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;

        int unpaidDue = context.getBorrowService().getTotalUnpaidDue(student.getUserId());

        gbc.gridx = 0;
        gbc.gridy = 0;
        JLabel balLbl = new JLabel("Current Balance:");
        balLbl.setFont(Theme.FONT_BODY_BOLD);
        balLbl.setForeground(Theme.TEXT_MUTED);
        form.add(balLbl, gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        JLabel balVal = new JLabel(Theme.formatTk(student.getBalance())
                + " (Avail: " + Theme.formatTk(student.getAvailableBalance()) + ")");
        balVal.setFont(Theme.FONT_BODY_BOLD);
        balVal.setForeground(Theme.TEXT_PRIMARY);
        form.add(balVal, gbc);

        gbc.gridx = 0;
        gbc.gridy = 1;
        gbc.weightx = 0.0;
        JLabel amtLbl = new JLabel("Amount (Tk 1 - 100000):");
        amtLbl.setFont(Theme.FONT_BODY_BOLD);
        form.add(amtLbl, gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        amountField.setBorder(Theme.createInputBorder());
        form.add(amountField, gbc);

        gbc.gridx = 0;
        gbc.gridy = 2;
        gbc.gridwidth = 2;
        String noteText = unpaidDue > 0
                ? "Unpaid due: " + Theme.formatTk(unpaidDue) + " (paid automatically on top up, oldest first)."
                : "Enter a whole number from Tk 1 to Tk 100000.";
        JLabel note = new JLabel(noteText);
        note.setFont(Theme.FONT_SMALL);
        note.setForeground(unpaidDue > 0 ? Theme.DANGER : Theme.TEXT_MUTED);
        form.add(note, gbc);

        return form;
    }

    private JPanel buildFooter() {
        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 12));
        footer.setBackground(Theme.BG_CARD);
        footer.setBorder(BorderFactory.createEmptyBorder(0, 14, 4, 14));

        JButton cancelBtn = new JButton("Cancel");
        Theme.styleSecondaryButton(cancelBtn);
        cancelBtn.addActionListener(e -> dispose());

        JButton topUpBtn = new JButton("Top Up");
        Theme.stylePrimaryButton(topUpBtn);
        topUpBtn.addActionListener(e -> onTopUp());

        footer.add(cancelBtn);
        footer.add(topUpBtn);
        getRootPane().setDefaultButton(topUpBtn);
        return footer;
    }

    private void onTopUp() {
        int amount;
        try {
            amount = Integer.parseInt(amountField.getText().trim());
        } catch (NumberFormatException ex) {
            Theme.showError(this, "Enter a valid whole number between Tk 1 and Tk 100000.");
            return;
        }
        if (amount < WalletService.MIN_DEPOSIT || amount > WalletService.MAX_DEPOSIT) {
            Theme.showError(this,
                    "Amount must be a whole number from Tk " + WalletService.MIN_DEPOSIT
                            + " to Tk " + WalletService.MAX_DEPOSIT + ".");
            return;
        }

        try {
            WalletService.TopUpResult result = context.getWalletService().topUp(student, amount);
            this.succeeded = true;
            context.notifyStateChanged();

            StringBuilder msg = new StringBuilder();
            msg.append("Added ").append(Theme.formatTk(amount))
                    .append(" (Ref: ").append(result.getDepositTransaction().getReference()).append(").\n");
            if (result.getDuesPaid() > 0) {
                msg.append("Auto-paid unpaid dues: ").append(Theme.formatTk(result.getDuesPaid())).append(" (oldest first).\n");
                if (result.getRemainingDue() > 0) {
                    msg.append("Remaining unpaid due: ").append(Theme.formatTk(result.getRemainingDue())).append(".\n");
                }
            }
            msg.append("New Balance: ").append(Theme.formatTk(student.getBalance()))
                    .append(" (Available: ").append(Theme.formatTk(student.getAvailableBalance())).append(")");

            Theme.showInfo(this, msg.toString());
            dispose();
        } catch (BorrowBoxException ex) {
            Theme.showError(this, ex.getMessage());
        }
    }
}
