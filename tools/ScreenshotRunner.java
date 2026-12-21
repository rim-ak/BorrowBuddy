import borrowbox.data.FileStorage;
import borrowbox.data.FileStorage.LoadResult;
import borrowbox.model.BorrowRequest;
import borrowbox.model.Item;
import borrowbox.model.Student;
import borrowbox.model.User;
import borrowbox.ui.AppContext;
import borrowbox.ui.BorrowRequestDialog;
import borrowbox.ui.DemoPayDialog;
import borrowbox.ui.ItemDetailsDialog;
import borrowbox.ui.ItemDialog;
import borrowbox.ui.LoginFrame;
import borrowbox.ui.MainFrame;
import borrowbox.ui.RatingDialog;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.atomic.AtomicReference;
import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/**
 * Throwaway screenshot capture helper (kept outside src/borrowbox).
 * Launches the real Swing frames/dialogs on the EDT and renders them to PNGs.
 */
public final class ScreenshotRunner {
    private static final Path OUT_DIR = Paths.get("docs", "screenshots");

    private ScreenshotRunner() {
    }

    public static void main(String[] args) throws Exception {
        Files.createDirectories(OUT_DIR);
        // Set cross-platform clean rendering matching the app Theme.
        SwingUtilities.invokeAndWait(() -> {
            try {
                borrowbox.ui.Theme.applyLookAndFeel();
            } catch (Exception ignored) {
            }
        });

        FileStorage storage = new FileStorage();
        LoadResult loaded = storage.loadOrCreateSampleData();
        AppContext ctx = new AppContext(loaded.getStore(), FileStorage.inMemoryOnly());

        // 01 & 02: LoginFrame (Sign In and Register cards)
        AtomicReference<LoginFrame> loginRef = new AtomicReference<>();
        runOnEdt(() -> {
            LoginFrame login = new LoginFrame(ctx);
            login.setLocation(50, 50);
            login.setVisible(true);
            loginRef.set(login);
        });
        pause(300);
        captureWindow(loginRef.get(), "01_login.png");

        runOnEdt(() -> {
            JButton regTab = findButton(loginRef.get(), "Register");
            if (regTab != null) {
                regTab.doClick();
            }
        });
        pause(300);
        captureWindow(loginRef.get(), "02_register.png");
        runOnEdt(() -> loginRef.get().dispose());

        // 03, 07, 08, 09, 13, 14, 15: S101 workspace
        AtomicReference<MainFrame> s101FrameRef = new AtomicReference<>();
        AtomicReference<Student> s101Ref = new AtomicReference<>();
        runOnEdt(() -> {
            Student s101 = (Student) loginSafe(ctx, "S101", "1234");
            s101Ref.set(s101);
            MainFrame frame = new MainFrame(ctx, s101);
            frame.setSize(1280, 740);
            frame.setLocation(40, 40);
            frame.setVisible(true);
            frame.showPage(MainFrame.PAGE_DASHBOARD);
            s101FrameRef.set(frame);
        });
        pause(300);
        captureWindow(s101FrameRef.get(), "03_student_dashboard.png");

        // 07: My Items
        runOnEdt(() -> s101FrameRef.get().showPage(MainFrame.PAGE_MY_ITEMS));
        pause(250);
        captureWindow(s101FrameRef.get(), "07_my_items.png");

        // 08: Add Item dialog (free listing)
        AtomicReference<ItemDialog> itemDlgRef = new AtomicReference<>();
        runOnEdt(() -> {
            ItemDialog dlg = new ItemDialog(s101FrameRef.get(), ctx, null);
            dlg.setModal(false);
            dlg.setLocationRelativeTo(s101FrameRef.get());
            dlg.setVisible(true);
            itemDlgRef.set(dlg);
        });
        pause(250);
        captureDialog(itemDlgRef.get(), "08_add_item.png");
        runOnEdt(() -> itemDlgRef.get().dispose());

        // 09: S101 Requests -> Incoming (select REQ-103 so Approve/Reject enabled)
        runOnEdt(() -> {
            s101FrameRef.get().showPage(MainFrame.PAGE_REQUESTS);
            JTable tbl = findVisibleTable(s101FrameRef.get());
            selectRowById(tbl, "REQ-103");
        });
        pause(250);
        captureWindow(s101FrameRef.get(), "09_requests_incoming.png");

        // 13: History (both tabs visible; switch to Lent by me for rich multi-row data)
        runOnEdt(() -> {
            s101FrameRef.get().showPage(MainFrame.PAGE_HISTORY);
            JTabbedPane tabs = findVisibleTabbedPane(s101FrameRef.get());
            if (tabs != null && tabs.getTabCount() > 1) {
                tabs.setSelectedIndex(1);
            }
        });
        pause(250);
        captureWindow(s101FrameRef.get(), "13_history.png");

        // 14: Rating dialog (for REQ-101)
        AtomicReference<RatingDialog> ratingDlgRef = new AtomicReference<>();
        runOnEdt(() -> {
            BorrowRequest req101 = ctx.getBorrowService().findRequestById("REQ-101");
            RatingDialog dlg = new RatingDialog(s101FrameRef.get(), ctx, req101);
            dlg.setModal(false);
            dlg.setLocationRelativeTo(s101FrameRef.get());
            dlg.setVisible(true);
            ratingDlgRef.set(dlg);
        });
        pause(250);
        captureDialog(ratingDlgRef.get(), "14_rating.png");
        runOnEdt(() -> ratingDlgRef.get().dispose());

        // 15: Profile with average rating
        runOnEdt(() -> s101FrameRef.get().showPage(MainFrame.PAGE_PROFILE));
        pause(250);
        captureWindow(s101FrameRef.get(), "15_profile.png");
        runOnEdt(() -> s101FrameRef.get().dispose());

        // 04, 05, 06, 12: S103 workspace
        AtomicReference<MainFrame> s103FrameRef = new AtomicReference<>();
        AtomicReference<Student> s103Ref = new AtomicReference<>();
        runOnEdt(() -> {
            Student s103 = (Student) loginSafe(ctx, "S103", "1234");
            s103Ref.set(s103);
            MainFrame frame = new MainFrame(ctx, s103);
            frame.setSize(1280, 740);
            frame.setLocation(40, 40);
            frame.setVisible(true);
            frame.showPage(MainFrame.PAGE_BROWSE);
            JTable tbl = findVisibleTable(frame);
            selectRowById(tbl, "ITM-102");
            s103FrameRef.set(frame);
        });
        pause(300);
        captureWindow(s103FrameRef.get(), "04_browse_items.png");

        // 05: Item Details dialog (phone hidden)
        AtomicReference<ItemDetailsDialog> detailsDlgRef = new AtomicReference<>();
        runOnEdt(() -> {
            Item itm101 = ctx.getItemService().findItemById("ITM-101");
            ItemDetailsDialog dlg = new ItemDetailsDialog(s103FrameRef.get(), ctx, itm101);
            dlg.setModal(false);
            dlg.setLocationRelativeTo(s103FrameRef.get());
            dlg.setVisible(true);
            detailsDlgRef.set(dlg);
        });
        pause(250);
        captureDialog(detailsDlgRef.get(), "05_item_details.png");
        runOnEdt(() -> detailsDlgRef.get().dispose());

        // 06: Borrow Request dialog (pickup spot + message filled in)
        AtomicReference<BorrowRequestDialog> borrowDlgRef = new AtomicReference<>();
        runOnEdt(() -> {
            Item itm102 = ctx.getItemService().findItemById("ITM-102");
            BorrowRequestDialog dlg = new BorrowRequestDialog(s103FrameRef.get(), ctx, itm102, s103Ref.get());
            dlg.setModal(false);
            dlg.setLocationRelativeTo(s103FrameRef.get());
            prefillBorrowDialog(dlg, "3", "Central Library Gate", "Will return after OOP lab quiz.");
            dlg.setVisible(true);
            borrowDlgRef.set(dlg);
        });
        pause(250);
        captureDialog(borrowDlgRef.get(), "06_borrow_request.png");
        runOnEdt(() -> borrowDlgRef.get().dispose());

        // 12: Top Up dialog ("Demo only, no real money")
        AtomicReference<DemoPayDialog> topUpDlgRef = new AtomicReference<>();
        runOnEdt(() -> {
            DemoPayDialog dlg = new DemoPayDialog(s103FrameRef.get(), ctx, s103Ref.get());
            dlg.setModal(false);
            dlg.setLocationRelativeTo(s103FrameRef.get());
            JTextField amtField = findFirstTextField(dlg);
            if (amtField != null) {
                amtField.setText("100");
            }
            dlg.setVisible(true);
            topUpDlgRef.set(dlg);
        });
        pause(250);
        captureDialog(topUpDlgRef.get(), "12_topup.png");
        runOnEdt(() -> {
            topUpDlgRef.get().dispose();
            s103FrameRef.get().dispose();
        });

        // 10 & 11: S102 workspace
        AtomicReference<MainFrame> s102FrameRef = new AtomicReference<>();
        runOnEdt(() -> {
            Student s102 = (Student) loginSafe(ctx, "S102", "1234");
            MainFrame frame = new MainFrame(ctx, s102);
            frame.setSize(1280, 740);
            frame.setLocation(40, 40);
            frame.setVisible(true);
            frame.showPage(MainFrame.PAGE_REQUESTS);
            JTabbedPane tabs = findVisibleTabbedPane(frame);
            if (tabs != null && tabs.getTabCount() > 1) {
                tabs.setSelectedIndex(1); // Outgoing (As Borrower)
            }
            JTable tbl = findVisibleTable(frame);
            selectRowById(tbl, "REQ-102");
            s102FrameRef.set(frame);
        });
        pause(300);
        captureWindow(s102FrameRef.get(), "10_requests_outgoing.png");

        runOnEdt(() -> s102FrameRef.get().showPage(MainFrame.PAGE_WALLET));
        pause(250);
        captureWindow(s102FrameRef.get(), "11_wallet.png");
        runOnEdt(() -> s102FrameRef.get().dispose());

        // 16, 17, 18: Admin workspace
        AtomicReference<MainFrame> adminFrameRef = new AtomicReference<>();
        runOnEdt(() -> {
            User admin = loginSafe(ctx, "admin", "admin123");
            MainFrame frame = new MainFrame(ctx, admin);
            frame.setSize(1280, 740);
            frame.setLocation(40, 40);
            frame.setVisible(true);
            frame.showPage(MainFrame.PAGE_ADMIN_INCOME);
            adminFrameRef.set(frame);
        });
        pause(300);
        captureWindow(adminFrameRef.get(), "16_admin_income.png");

        runOnEdt(() -> {
            adminFrameRef.get().showPage(MainFrame.PAGE_ADMIN_REQUESTS);
            JTable tbl = findVisibleTable(adminFrameRef.get());
            selectRowById(tbl, "REQ-104");
        });
        pause(250);
        captureWindow(adminFrameRef.get(), "17_admin_requests.png");

        runOnEdt(() -> adminFrameRef.get().showPage(MainFrame.PAGE_ADMIN_STUDENTS));
        pause(250);
        captureWindow(adminFrameRef.get(), "18_admin_students_transactions.png");
        runOnEdt(() -> adminFrameRef.get().dispose());

        // Ensure clean exit (no leftover Swing daemon threads).
        System.out.println("ALL 18 SCREENSHOTS CAPTURED TO " + OUT_DIR.toAbsolutePath());
        System.exit(0);
    }

    private static User loginSafe(AppContext ctx, String id, String pass) {
        try {
            return ctx.getAuthService().login(id, pass);
        } catch (Exception ex) {
            throw new IllegalStateException("Login failed for " + id + ": " + ex.getMessage(), ex);
        }
    }

    private static void captureWindow(JFrame frame, String filename) throws Exception {
        runOnEdt(() -> {
            frame.validate();
            frame.repaint();
            Component content = frame.getContentPane();
            int w = Math.max(1, content.getWidth());
            int h = Math.max(1, content.getHeight());
            BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            content.printAll(g);
            g.dispose();
            savePng(img, filename);
        });
    }

    private static void captureDialog(JDialog dialog, String filename) throws Exception {
        runOnEdt(() -> {
            dialog.validate();
            dialog.repaint();
            Component content = dialog.getContentPane();
            int w = Math.max(1, content.getWidth());
            int h = Math.max(1, content.getHeight());
            BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = img.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            content.printAll(g);
            g.dispose();
            savePng(img, filename);
        });
    }

    private static void savePng(BufferedImage img, String filename) {
        try {
            File out = OUT_DIR.resolve(filename).toFile();
            ImageIO.write(img, "png", out);
            System.out.println("Saved " + out.getPath() + " (" + img.getWidth() + "x" + img.getHeight() + ")");
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to write " + filename, ex);
        }
    }

    private static void runOnEdt(Runnable task) throws Exception {
        SwingUtilities.invokeAndWait(task);
    }

    private static void pause(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
            Thread.currentThread().interrupt();
        }
    }

    private static JButton findButton(Container root, String text) {
        for (Component c : root.getComponents()) {
            if (c instanceof JButton && text.equals(((JButton) c).getText())) {
                return (JButton) c;
            }
            if (c instanceof Container) {
                JButton nested = findButton((Container) c, text);
                if (nested != null) {
                    return nested;
                }
            }
        }
        return null;
    }

    private static JTabbedPane findVisibleTabbedPane(Container root) {
        if (!root.isVisible()) {
            return null;
        }
        for (Component c : root.getComponents()) {
            if (c instanceof JTabbedPane && c.isVisible()) {
                return (JTabbedPane) c;
            }
            if (c instanceof Container) {
                JTabbedPane nested = findVisibleTabbedPane((Container) c);
                if (nested != null) {
                    return nested;
                }
            }
        }
        return null;
    }

    private static JTable findVisibleTable(Container root) {
        if (!root.isVisible()) {
            return null;
        }
        for (Component c : root.getComponents()) {
            if (c instanceof JTable && c.isShowing()) {
                return (JTable) c;
            }
            if (c instanceof Container) {
                JTable nested = findVisibleTable((Container) c);
                if (nested != null) {
                    return nested;
                }
            }
        }
        return null;
    }

    private static void selectRowById(JTable table, String id) {
        if (table == null) {
            System.out.println("WARN: table not found when selecting " + id);
            return;
        }
        for (int r = 0; r < table.getRowCount(); r++) {
            Object val = table.getValueAt(r, 0);
            if (id.equals(String.valueOf(val))) {
                table.setRowSelectionInterval(r, r);
                return;
            }
        }
        System.out.println("WARN: row not found: " + id);
    }

    private static JTextField findFirstTextField(Container root) {
        for (Component c : root.getComponents()) {
            if (c instanceof JTextField) {
                return (JTextField) c;
            }
            if (c instanceof Container) {
                JTextField nested = findFirstTextField((Container) c);
                if (nested != null) {
                    return nested;
                }
            }
        }
        return null;
    }

    private static void prefillBorrowDialog(Container root, String days, String spot, String message) {
        java.util.ArrayList<JTextField> fields = new java.util.ArrayList<>();
        collectTextFields(root, fields);
        if (fields.size() >= 2) {
            fields.get(0).setText(days);
            fields.get(1).setText(spot);
        }
        JTextArea area = findFirstTextArea(root);
        if (area != null) {
            area.setText(message);
        }
    }

    private static void collectTextFields(Container root, java.util.ArrayList<JTextField> out) {
        for (Component c : root.getComponents()) {
            if (c instanceof JTextField) {
                out.add((JTextField) c);
            } else if (c instanceof Container) {
                collectTextFields((Container) c, out);
            }
        }
    }

    private static JTextArea findFirstTextArea(Container root) {
        for (Component c : root.getComponents()) {
            if (c instanceof JTextArea) {
                return (JTextArea) c;
            }
            if (c instanceof Container) {
                JTextArea nested = findFirstTextArea((Container) c);
                if (nested != null) {
                    return nested;
                }
            }
        }
        return null;
    }
}
