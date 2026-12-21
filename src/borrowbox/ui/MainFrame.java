package borrowbox.ui;

import borrowbox.model.Student;
import borrowbox.model.User;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * Main application window featuring a dark left sidebar, header bar, and CardLayout pages.
 * Sized to remain crisp and comfortable at 1366x768.
 */
public final class MainFrame extends JFrame {
    private static final long serialVersionUID = 1L;

    public static final String PAGE_DASHBOARD = "DASHBOARD";
    public static final String PAGE_BROWSE = "BROWSE";
    public static final String PAGE_MY_ITEMS = "MY_ITEMS";
    public static final String PAGE_REQUESTS = "REQUESTS";
    public static final String PAGE_HISTORY = "HISTORY";
    public static final String PAGE_WALLET = "WALLET";
    public static final String PAGE_PROFILE = "PROFILE";

    public static final String PAGE_ADMIN_INCOME = "ADMIN_INCOME";
    public static final String PAGE_ADMIN_STUDENTS = "ADMIN_STUDENTS";
    public static final String PAGE_ADMIN_ITEMS = "ADMIN_ITEMS";
    public static final String PAGE_ADMIN_REQUESTS = "ADMIN_REQUESTS";
    public static final String PAGE_ADMIN_TRANSACTIONS = "ADMIN_TRANSACTIONS";

    private final transient AppContext context;
    private final User currentUser;

    private final CardLayout cardLayout = new CardLayout();
    private final JPanel contentPanel = new JPanel(cardLayout);
    private final JPanel navButtonsPanel = new JPanel();

    private final transient Map<String, Refreshable> pages = new LinkedHashMap<>();
    private final transient Map<String, JButton> navButtons = new LinkedHashMap<>();
    private final transient Map<String, String> pageTitles = new LinkedHashMap<>();

    private final JLabel pageTitleLabel = new JLabel("Dashboard");
    private final JLabel userInfoLabel = new JLabel();
    private final JLabel balanceBadgeLabel = new JLabel();

    private String activePageKey;

    public MainFrame(AppContext context, User currentUser) {
        super("BorrowBuddy - " + currentUser.getRole() + " Workspace");
        this.context = context;
        this.currentUser = currentUser;

        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(1280, 740);
        setMinimumSize(new Dimension(1080, 660));
        setLocationRelativeTo(null);

        JPanel root = new JPanel(new BorderLayout());
        root.add(buildSidebar(), BorderLayout.WEST);

        JPanel rightArea = new JPanel(new BorderLayout());
        rightArea.add(buildHeaderBar(), BorderLayout.NORTH);
        rightArea.add(contentPanel, BorderLayout.CENTER);
        root.add(rightArea, BorderLayout.CENTER);

        setContentPane(root);

        context.setChromeRefreshListener(this::refreshHeaderChrome);
        registerRolePages();
        refreshHeaderChrome();
    }

    private JPanel buildSidebar() {
        JPanel sidebar = new JPanel(new BorderLayout());
        sidebar.setPreferredSize(new Dimension(230, 740));
        sidebar.setBackground(Theme.BG_SIDEBAR);

        JPanel brandBox = new JPanel();
        brandBox.setLayout(new BoxLayout(brandBox, BoxLayout.Y_AXIS));
        brandBox.setBackground(Theme.BG_SIDEBAR);
        brandBox.setBorder(BorderFactory.createEmptyBorder(22, 18, 18, 18));

        JLabel title = new JLabel("BorrowBuddy");
        title.setFont(Theme.FONT_BRAND);
        title.setForeground(Color.WHITE);

        JLabel roleBadge = new JLabel(currentUser.getRole().toUpperCase() + " PORTAL");
        roleBadge.setFont(Theme.FONT_SMALL);
        roleBadge.setForeground(new Color(148, 163, 184));

        brandBox.add(title);
        brandBox.add(Box.createVerticalStrut(4));
        brandBox.add(roleBadge);
        sidebar.add(brandBox, BorderLayout.NORTH);

        navButtonsPanel.setLayout(new BoxLayout(navButtonsPanel, BoxLayout.Y_AXIS));
        navButtonsPanel.setBackground(Theme.BG_SIDEBAR);
        navButtonsPanel.setBorder(BorderFactory.createEmptyBorder(8, 0, 8, 0));
        sidebar.add(navButtonsPanel, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout());
        footer.setBackground(Theme.BG_SIDEBAR);
        footer.setBorder(BorderFactory.createEmptyBorder(12, 16, 18, 16));
        JButton logoutBtn = new JButton("Log Out");
        Theme.styleSecondaryButton(logoutBtn);
        logoutBtn.addActionListener(e -> handleLogout());
        footer.add(logoutBtn, BorderLayout.CENTER);
        sidebar.add(footer, BorderLayout.SOUTH);

        return sidebar;
    }

    private JPanel buildHeaderBar() {
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(Theme.BG_CARD);
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER_LIGHT),
                BorderFactory.createEmptyBorder(12, 20, 12, 20)));

        pageTitleLabel.setFont(Theme.FONT_TITLE);
        pageTitleLabel.setForeground(Theme.TEXT_PRIMARY);
        header.add(pageTitleLabel, BorderLayout.WEST);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 12, 0));
        right.setBackground(Theme.BG_CARD);

        balanceBadgeLabel.setFont(Theme.FONT_BODY_BOLD);
        balanceBadgeLabel.setOpaque(true);
        balanceBadgeLabel.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));

        userInfoLabel.setFont(Theme.FONT_BODY_BOLD);
        userInfoLabel.setForeground(Theme.TEXT_PRIMARY);

        JButton refreshBtn = new JButton("Refresh");
        Theme.styleSecondaryButton(refreshBtn);
        refreshBtn.addActionListener(e -> {
            if (activePageKey != null) {
                showPage(activePageKey);
            }
        });

        right.add(balanceBadgeLabel);
        right.add(userInfoLabel);
        right.add(refreshBtn);
        header.add(right, BorderLayout.EAST);
        return header;
    }

    private void registerRolePages() {
        if (currentUser.isAdmin()) {
            context.setDepositLauncher(null);
            addPage(PAGE_ADMIN_INCOME, "Income", new AdminIncomePanel(context));
            addPage(PAGE_ADMIN_STUDENTS, "Students", new AdminStudentsPanel(context));
            addPage(PAGE_ADMIN_ITEMS, "Items", new AdminItemsPanel(context));
            addPage(PAGE_ADMIN_REQUESTS, "Requests", new AdminRequestsPanel(context));
            addPage(PAGE_ADMIN_TRANSACTIONS, "Transactions", new AdminTransactionsPanel(context));
            showPage(PAGE_ADMIN_INCOME);
            return;
        }
        Student student = Student.fromUser(currentUser);
        if (student == null) {
            return;
        }
        context.setDepositLauncher(ownerFrame -> {
            java.awt.Frame parent = ownerFrame != null ? ownerFrame : this;
            DemoPayDialog dialog = new DemoPayDialog(parent, context, student);
            dialog.setVisible(true);
            if (dialog.isSucceeded() && activePageKey != null) {
                Refreshable active = pages.get(activePageKey);
                if (active != null) {
                    active.refreshData();
                }
            }
            return dialog.isSucceeded();
        });

        DashboardPanel dashboard = new DashboardPanel(context, this::showPage);
        dashboard.enableExtraQuickLinks(true, true);
        HistoryPanel historyPanel = new HistoryPanel(context);
        historyPanel.attachRateAction(req -> openRatingDialog(req, historyPanel));

        RequestsPanel requestsPanel = new RequestsPanel(context);
        requestsPanel.attachRateAction(req -> openRatingDialog(req, requestsPanel));

        addPage(PAGE_DASHBOARD, "Dashboard", dashboard);
        addPage(PAGE_BROWSE, "Browse Items", new BrowseItemsPanel(context));
        addPage(PAGE_MY_ITEMS, "My Items", new MyItemsPanel(context));
        addPage(PAGE_REQUESTS, "Requests", requestsPanel);
        addPage(PAGE_HISTORY, "History", historyPanel);
        addPage(PAGE_WALLET, "Wallet", new WalletPanel(context));
        addPage(PAGE_PROFILE, "Profile", new ProfilePanel(context));
        showPage(PAGE_DASHBOARD);
    }

    private void openRatingDialog(borrowbox.model.BorrowRequest req, Refreshable panelToRefresh) {
        RatingDialog dialog = new RatingDialog(this, context, req);
        dialog.setVisible(true);
        if (dialog.isSubmitted()) {
            panelToRefresh.refreshData();
        }
    }

    private <T extends JPanel & Refreshable> void addPage(String key, String label, T panel) {
        pages.put(key, panel);
        pageTitles.put(key, label);
        contentPanel.add(panel, key);

        JButton btn = new JButton(label);
        btn.addActionListener(e -> showPage(key));
        navButtons.put(key, btn);
        navButtonsPanel.add(btn);
        navButtonsPanel.add(Box.createVerticalStrut(2));
    }

    public void showPage(String key) {
        Refreshable page = pages.get(key);
        if (page == null) {
            return;
        }
        activePageKey = key;
        pageTitleLabel.setText(pageTitles.getOrDefault(key, "BorrowBuddy"));
        for (Map.Entry<String, JButton> entry : navButtons.entrySet()) {
            Theme.styleSidebarButton(entry.getValue(), entry.getKey().equals(key));
        }
        page.refreshData();
        cardLayout.show(contentPanel, key);
        refreshHeaderChrome();
    }

    private void refreshHeaderChrome() {
        userInfoLabel.setText(currentUser.getName() + " (" + currentUser.getUserId() + ")");
        Student student = Student.fromUser(currentUser);
        if (student != null) {
            int avail = student.getAvailableBalance();
            int bal = student.getBalance();
            int held = student.getHeldAmount();
            int due = context.getBorrowService().getTotalUnpaidDue(student.getUserId());
            balanceBadgeLabel.setVisible(true);
            String badge = "Avail: " + Theme.formatTk(avail);
            if (held > 0) {
                badge += " (Bal: " + Theme.formatTk(bal) + ", Held: " + Theme.formatTk(held) + ")";
            }
            if (due > 0) {
                badge += "  |  Due: " + Theme.formatTk(due);
            }
            balanceBadgeLabel.setText(badge);
            if (due > 0) {
                balanceBadgeLabel.setBackground(Theme.OVERDUE_BG);
                balanceBadgeLabel.setForeground(Theme.OVERDUE_FG);
            } else {
                balanceBadgeLabel.setBackground(new Color(220, 252, 231));
                balanceBadgeLabel.setForeground(new Color(22, 101, 52));
            }
        } else {
            balanceBadgeLabel.setVisible(false);
        }
    }

    private void handleLogout() {
        context.setChromeRefreshListener(null);
        context.setDepositLauncher(null);
        context.getAuthService().logout();
        dispose();
        new LoginFrame(context).setVisible(true);
    }
}
