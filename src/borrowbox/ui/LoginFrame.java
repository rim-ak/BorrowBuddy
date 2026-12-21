package borrowbox.ui;

import borrowbox.exception.BorrowBoxException;
import borrowbox.model.User;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;

/**
 * Initial authentication window offering Student/Admin Login and Student Registration.
 */
public final class LoginFrame extends JFrame {
    private static final long serialVersionUID = 1L;

    private static final String CARD_LOGIN = "LOGIN";
    private static final String CARD_REGISTER = "REGISTER";

    private final transient AppContext context;
    private final CardLayout formCards = new CardLayout();
    private final JPanel formCardPanel = new JPanel(formCards);

    private final JButton loginTabBtn = new JButton("Sign In");
    private final JButton registerTabBtn = new JButton("Register");

    private final JTextField loginIdField = new JTextField(20);
    private final JPasswordField loginPassField = new JPasswordField(20);
    private final JButton loginSubmitBtn = new JButton("Sign In");

    private final JTextField regNameField = new JTextField(20);
    private final JTextField regIdField = new JTextField(20);
    private final JTextField regPhoneField = new JTextField(20);
    private final JPasswordField regPassField = new JPasswordField(20);
    private final JPasswordField regConfirmField = new JPasswordField(20);
    private final JButton regSubmitBtn = new JButton("Create Account");

    public LoginFrame(AppContext context) {
        super("BorrowBuddy - Campus Lend & Borrow");
        this.context = context;
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(860, 565);
        setMinimumSize(new Dimension(780, 520));
        setLocationRelativeTo(null);

        JPanel root = new JPanel(new BorderLayout());
        root.add(buildLeftBrandPanel(), BorderLayout.WEST);
        root.add(buildRightAuthPanel(), BorderLayout.CENTER);
        setContentPane(root);
        switchMode(CARD_LOGIN);
    }

    private JPanel buildLeftBrandPanel() {
        JPanel left = new JPanel();
        left.setPreferredSize(new Dimension(330, 520));
        left.setBackground(Theme.BG_SIDEBAR);
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        left.setBorder(BorderFactory.createEmptyBorder(36, 30, 30, 30));

        JLabel brand = new JLabel("BorrowBuddy");
        brand.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 30));
        brand.setForeground(Color.WHITE);

        JLabel tagline = new JLabel("<html>Campus Peer-to-Peer Lending<br>&amp; Student Rental Hub</html>");
        tagline.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
        tagline.setForeground(Theme.TEXT_SIDEBAR);

        JLabel features = new JLabel("<html><br>"
                + "• Lend books, calculators, lab &amp; drawing gear<br><br>"
                + "• Posting items is <b>free</b><br><br>"
                + "• <b>10%</b> platform fee on rent when return is confirmed<br><br>"
                + "• Simple wallet top-up (demo only, no real money)</html>");
        features.setFont(Theme.FONT_BODY);
        features.setForeground(new Color(226, 232, 240));

        JLabel demoInfo = new JLabel("<html><b>Demo Accounts</b><br>"
                + "Students: S101, S102, S103 (pass: 1234)<br>"
                + "Admin: admin (pass: admin123)</html>");
        demoInfo.setFont(Theme.FONT_SMALL);
        demoInfo.setForeground(new Color(148, 163, 184));

        left.add(brand);
        left.add(Box.createVerticalStrut(10));
        left.add(tagline);
        left.add(Box.createVerticalStrut(18));
        left.add(features);
        left.add(Box.createVerticalGlue());
        left.add(demoInfo);
        return left;
    }

    private JPanel buildRightAuthPanel() {
        JPanel right = new JPanel(new BorderLayout(0, 16));
        right.setBackground(Theme.BG_CARD);
        right.setBorder(BorderFactory.createEmptyBorder(30, 40, 30, 40));

        // Top mode switch buttons
        JPanel tabBar = new JPanel(new java.awt.GridLayout(1, 2, 10, 0));
        tabBar.setBackground(Theme.BG_CARD);
        tabBar.add(loginTabBtn);
        tabBar.add(registerTabBtn);
        loginTabBtn.addActionListener(e -> switchMode(CARD_LOGIN));
        registerTabBtn.addActionListener(e -> switchMode(CARD_REGISTER));
        right.add(tabBar, BorderLayout.NORTH);

        formCardPanel.setBackground(Theme.BG_CARD);
        formCardPanel.add(buildLoginForm(), CARD_LOGIN);
        formCardPanel.add(buildRegisterForm(), CARD_REGISTER);
        right.add(formCardPanel, BorderLayout.CENTER);
        return right;
    }

    private JPanel buildLoginForm() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(Theme.BG_CARD);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(8, 2, 8, 2);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;

        loginIdField.setBorder(Theme.createInputBorder());
        loginPassField.setBorder(Theme.createInputBorder());
        Theme.stylePrimaryButton(loginSubmitBtn);
        loginSubmitBtn.addActionListener(e -> handleLogin());

        int row = 0;
        JLabel title = new JLabel("Welcome Back");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.TEXT_PRIMARY);
        gbc.gridx = 0;
        gbc.gridy = row++;
        panel.add(title, gbc);

        JLabel sub = new JLabel("Sign in using your Student ID or admin account.");
        sub.setFont(Theme.FONT_SMALL);
        sub.setForeground(Theme.TEXT_MUTED);
        gbc.gridy = row++;
        panel.add(sub, gbc);

        gbc.gridy = row++;
        panel.add(makeFieldLabel("Student / User ID"), gbc);
        gbc.gridy = row++;
        panel.add(loginIdField, gbc);

        gbc.gridy = row++;
        panel.add(makeFieldLabel("Password"), gbc);
        gbc.gridy = row++;
        panel.add(loginPassField, gbc);

        gbc.gridy = row++;
        gbc.insets = new Insets(16, 2, 4, 2);
        panel.add(loginSubmitBtn, gbc);

        return panel;
    }

    private JPanel buildRegisterForm() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBackground(Theme.BG_CARD);
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 2, 5, 2);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        gbc.weightx = 1.0;

        regNameField.setBorder(Theme.createInputBorder());
        regIdField.setBorder(Theme.createInputBorder());
        regPhoneField.setBorder(Theme.createInputBorder());
        regPassField.setBorder(Theme.createInputBorder());
        regConfirmField.setBorder(Theme.createInputBorder());
        Theme.styleSuccessButton(regSubmitBtn);
        regSubmitBtn.addActionListener(e -> handleRegister());

        int row = 0;
        JLabel title = new JLabel("Student Registration");
        title.setFont(Theme.FONT_TITLE);
        title.setForeground(Theme.TEXT_PRIMARY);
        gbc.gridx = 0;
        gbc.gridy = row++;
        panel.add(title, gbc);

        JLabel sub = new JLabel("Starts with Tk 0. Posting is free; top up anytime for paid loans.");
        sub.setFont(Theme.FONT_SMALL);
        sub.setForeground(Theme.TEXT_MUTED);
        gbc.gridy = row++;
        panel.add(sub, gbc);

        gbc.gridy = row++;
        panel.add(makeFieldLabel("Full Name"), gbc);
        gbc.gridy = row++;
        panel.add(regNameField, gbc);

        gbc.gridy = row++;
        panel.add(makeFieldLabel("Unique Student ID (e.g., S104)"), gbc);
        gbc.gridy = row++;
        panel.add(regIdField, gbc);

        gbc.gridy = row++;
        panel.add(makeFieldLabel("Phone Number (11 digits, e.g., 01700000000)"), gbc);
        gbc.gridy = row++;
        panel.add(regPhoneField, gbc);

        gbc.gridy = row++;
        panel.add(makeFieldLabel("Password (min 4 characters)"), gbc);
        gbc.gridy = row++;
        panel.add(regPassField, gbc);

        gbc.gridy = row++;
        panel.add(makeFieldLabel("Confirm Password"), gbc);
        gbc.gridy = row++;
        panel.add(regConfirmField, gbc);

        gbc.gridy = row++;
        gbc.insets = new Insets(14, 2, 4, 2);
        panel.add(regSubmitBtn, gbc);

        return panel;
    }

    private void switchMode(String card) {
        formCards.show(formCardPanel, card);
        boolean isLogin = CARD_LOGIN.equals(card);
        if (isLogin) {
            Theme.stylePrimaryButton(loginTabBtn);
            Theme.styleSecondaryButton(registerTabBtn);
            getRootPane().setDefaultButton(loginSubmitBtn);
            javax.swing.SwingUtilities.invokeLater(loginIdField::requestFocusInWindow);
        } else {
            Theme.styleSecondaryButton(loginTabBtn);
            Theme.stylePrimaryButton(registerTabBtn);
            getRootPane().setDefaultButton(regSubmitBtn);
            javax.swing.SwingUtilities.invokeLater(regNameField::requestFocusInWindow);
        }
    }

    private void handleLogin() {
        String id = loginIdField.getText();
        String pass = new String(loginPassField.getPassword());
        try {
            User user = context.getAuthService().login(id, pass);
            openMainWindow(user);
        } catch (BorrowBoxException ex) {
            Theme.showError(this, ex.getMessage());
        }
    }

    private void handleRegister() {
        String name = regNameField.getText();
        String studentId = regIdField.getText();
        String phone = regPhoneField.getText();
        String pass = new String(regPassField.getPassword());
        String confirm = new String(regConfirmField.getPassword());
        if (!pass.equals(confirm)) {
            Theme.showError(this, "Passwords do not match.");
            return;
        }
        try {
            User student = context.getAuthService().registerAndLogin(name, studentId, phone, pass);
            Theme.showInfo(this,
                    "Welcome, " + student.getName() + "! Your wallet starts at Tk 0.\n"
                    + "Posting items is free, and you can top up anytime for paid loans.");
            openMainWindow(student);
        } catch (BorrowBoxException ex) {
            Theme.showError(this, ex.getMessage());
        }
    }

    private void openMainWindow(User user) {
        dispose();
        MainFrame mainFrame = new MainFrame(context, user);
        mainFrame.setVisible(true);
    }

    private static JLabel makeFieldLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(Theme.FONT_BODY_BOLD);
        label.setForeground(Theme.TEXT_PRIMARY);
        return label;
    }
}
