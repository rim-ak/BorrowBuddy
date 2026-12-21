package borrowbox.ui;

import borrowbox.exception.BorrowBoxException;
import borrowbox.model.BorrowRequest;
import borrowbox.model.Item;
import borrowbox.model.Student;
import borrowbox.model.User;
import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Frame;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

/**
 * Modal dialog for submitting a 1-5 star peer rating with an optional comment after a return.
 */
public final class RatingDialog extends JDialog {
    private static final long serialVersionUID = 1L;

    private final transient AppContext context;
    private final BorrowRequest request;
    private boolean submitted = false;

    private final JRadioButton[] starRadios = new JRadioButton[5];
    private final JTextArea commentArea = new JTextArea(4, 24);

    public RatingDialog(Frame ownerFrame, AppContext context, BorrowRequest request) {
        super(ownerFrame, "Rate Transaction - " + request.getRequestId(), true);
        this.context = context;
        this.request = request;

        setSize(450, 340);
        setLocationRelativeTo(ownerFrame);
        setResizable(false);

        JPanel root = new JPanel(new BorderLayout(12, 12));
        root.setBackground(Theme.BG_CARD);
        root.setBorder(BorderFactory.createEmptyBorder(18, 20, 16, 20));

        User current = context.getAuthService().getCurrentUser();
        String targetId = (current != null && current.getUserId().equals(request.getBorrowerId()))
                ? request.getOwnerId()
                : request.getBorrowerId();
        Student target = context.getAuthService().findStudentById(targetId);
        Item item = context.getItemService().findItemById(request.getItemId());

        JLabel title = new JLabel("Rate " + (target == null ? targetId : target.getName()));
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.TEXT_PRIMARY);
        root.add(title, BorderLayout.NORTH);

        JPanel form = new JPanel(new GridBagLayout());
        form.setBackground(Theme.BG_CARD);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(6, 4, 6, 8);
        gbc.anchor = GridBagConstraints.NORTHWEST;
        gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridx = 0;
        gbc.gridy = 0;
        JLabel itemLbl = new JLabel("Item:");
        itemLbl.setFont(Theme.FONT_BODY_BOLD);
        itemLbl.setForeground(Theme.TEXT_MUTED);
        form.add(itemLbl, gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        form.add(new JLabel(item == null ? request.getItemId() : item.getName()), gbc);

        gbc.gridx = 0;
        gbc.gridy = 1;
        gbc.weightx = 0.0;
        JLabel starsLbl = new JLabel("Rating:");
        starsLbl.setFont(Theme.FONT_BODY_BOLD);
        form.add(starsLbl, gbc);

        JPanel starsRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        starsRow.setBackground(Theme.BG_CARD);
        ButtonGroup group = new ButtonGroup();
        for (int i = 0; i < 5; i++) {
            int stars = i + 1;
            JRadioButton rb = new JRadioButton(stars + " ★");
            rb.setBackground(Theme.BG_CARD);
            rb.setFont(Theme.FONT_BODY_BOLD);
            starRadios[i] = rb;
            group.add(rb);
            starsRow.add(rb);
        }
        starRadios[4].setSelected(true);
        gbc.gridx = 1;
        gbc.weightx = 1.0;
        form.add(starsRow, gbc);

        gbc.gridx = 0;
        gbc.gridy = 2;
        gbc.weightx = 0.0;
        JLabel commentLbl = new JLabel("Comment (optional):");
        commentLbl.setFont(Theme.FONT_BODY_BOLD);
        form.add(commentLbl, gbc);

        gbc.gridx = 1;
        gbc.weightx = 1.0;
        gbc.weighty = 1.0;
        gbc.fill = GridBagConstraints.BOTH;
        commentArea.setLineWrap(true);
        commentArea.setWrapStyleWord(true);
        commentArea.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        form.add(new JScrollPane(commentArea), gbc);

        root.add(form, BorderLayout.CENTER);

        JPanel footer = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        footer.setBackground(Theme.BG_CARD);
        JButton cancelBtn = new JButton("Cancel");
        Theme.styleSecondaryButton(cancelBtn);
        cancelBtn.addActionListener(e -> dispose());

        JButton submitBtn = new JButton("Submit Rating");
        Theme.stylePrimaryButton(submitBtn);
        submitBtn.addActionListener(e -> onSubmit());
        footer.add(cancelBtn);
        footer.add(submitBtn);
        root.add(footer, BorderLayout.SOUTH);

        getRootPane().setDefaultButton(submitBtn);
        Theme.bindEscapeToClose(this);
        setContentPane(root);
    }

    public boolean isSubmitted() {
        return submitted;
    }

    private int getSelectedStars() {
        for (int i = 0; i < starRadios.length; i++) {
            if (starRadios[i].isSelected()) {
                return i + 1;
            }
        }
        return 5;
    }

    private void onSubmit() {
        try {
            context.getRatingService().submitRating(
                    context.getAuthService().getCurrentUser(),
                    request.getRequestId(),
                    getSelectedStars(),
                    commentArea.getText());
            submitted = true;
            context.notifyStateChanged();
            Theme.showInfo(this, "Thank you! Your rating has been recorded.");
            dispose();
        } catch (BorrowBoxException ex) {
            Theme.showError(this, ex.getMessage());
        }
    }
}
