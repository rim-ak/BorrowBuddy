package borrowbox.ui;

import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Insets;
import java.awt.event.KeyEvent;
import java.time.LocalDate;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.border.Border;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;

/**
 * Centralized colors, fonts, component stylers, and formatting helpers for BorrowBuddy.
 */
public final class Theme {
    public static final Color BG_APP = new Color(244, 246, 250);
    public static final Color BG_CARD = Color.WHITE;
    public static final Color BG_SIDEBAR = new Color(15, 23, 42);
    public static final Color BG_SIDEBAR_ACTIVE = new Color(30, 41, 59);
    public static final Color BG_SECONDARY = new Color(241, 245, 249);
    public static final Color BG_TABLE_HEADER = new Color(248, 250, 252);
    public static final Color BG_TABLE_ALT = new Color(249, 250, 252);
    public static final Color BG_SELECTION = new Color(219, 234, 254);

    public static final Color PRIMARY = new Color(37, 99, 235);
    public static final Color SUCCESS = new Color(5, 150, 105);
    public static final Color WARNING = new Color(217, 119, 6);
    public static final Color DANGER = new Color(220, 38, 38);

    public static final Color OVERDUE_BG = new Color(254, 226, 226);
    public static final Color OVERDUE_FG = new Color(153, 27, 27);

    public static final Color TEXT_PRIMARY = new Color(15, 23, 42);
    public static final Color TEXT_MUTED = new Color(100, 116, 139);
    public static final Color TEXT_SIDEBAR = new Color(203, 213, 225);
    public static final Color BORDER_LIGHT = new Color(226, 232, 240);
    public static final Color BORDER_INPUT = new Color(203, 213, 225);

    public static final Font FONT_BRAND = new Font(Font.SANS_SERIF, Font.BOLD, 22);
    public static final Font FONT_TITLE = new Font(Font.SANS_SERIF, Font.BOLD, 20);
    public static final Font FONT_SECTION = new Font(Font.SANS_SERIF, Font.BOLD, 15);
    public static final Font FONT_KPI = new Font(Font.SANS_SERIF, Font.BOLD, 22);
    public static final Font FONT_BODY = new Font(Font.SANS_SERIF, Font.PLAIN, 13);
    public static final Font FONT_BODY_BOLD = new Font(Font.SANS_SERIF, Font.BOLD, 13);
    public static final Font FONT_SMALL = new Font(Font.SANS_SERIF, Font.PLAIN, 12);
    public static final Font FONT_BUTTON = new Font(Font.SANS_SERIF, Font.BOLD, 13);

    private Theme() {
    }

    public static void applyLookAndFeel() {
        try {
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception ignored) {
            // Fall back to default Swing look and feel if unavailable.
        }
        UIManager.put("Panel.background", BG_APP);
        UIManager.put("OptionPane.background", BG_CARD);
        UIManager.put("OptionPane.messageForeground", TEXT_PRIMARY);
        UIManager.put("OptionPane.messageFont", FONT_BODY);
        UIManager.put("OptionPane.buttonFont", FONT_BUTTON);
        UIManager.put("TabbedPane.font", FONT_BODY_BOLD);
        UIManager.put("TabbedPane.background", BG_APP);
        UIManager.put("TabbedPane.selected", BG_CARD);
        UIManager.put("ComboBox.font", FONT_BODY);
        UIManager.put("ComboBox.background", Color.WHITE);
        UIManager.put("TextField.font", FONT_BODY);
        UIManager.put("PasswordField.font", FONT_BODY);
        UIManager.put("TextArea.font", FONT_BODY);
        UIManager.put("Label.font", FONT_BODY);
        UIManager.put("CheckBox.font", FONT_BODY);
    }

    public static void stylePrimaryButton(JButton button) {
        styleSolidButton(button, PRIMARY, Color.WHITE);
    }

    public static void styleSuccessButton(JButton button) {
        styleSolidButton(button, SUCCESS, Color.WHITE);
    }

    public static void styleDangerButton(JButton button) {
        styleSolidButton(button, DANGER, Color.WHITE);
    }

    public static void styleWarningButton(JButton button) {
        styleSolidButton(button, WARNING, Color.WHITE);
    }

    public static void styleSecondaryButton(JButton button) {
        button.setFont(FONT_BUTTON);
        button.setOpaque(true);
        button.setFocusPainted(false);
        button.setMargin(new Insets(7, 14, 7, 14));
        applySecondaryButtonState(button);
        button.addPropertyChangeListener("enabled", evt -> applySecondaryButtonState(button));
    }

    private static void applySecondaryButtonState(JButton button) {
        if (button.isEnabled()) {
            button.setBackground(BG_SECONDARY);
            button.setForeground(TEXT_PRIMARY);
            button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            button.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(BORDER_INPUT, 1),
                    BorderFactory.createEmptyBorder(6, 13, 6, 13)));
        } else {
            button.setBackground(new Color(241, 245, 249));
            button.setForeground(new Color(148, 163, 184));
            button.setCursor(Cursor.getDefaultCursor());
            button.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(BORDER_LIGHT, 1),
                    BorderFactory.createEmptyBorder(6, 13, 6, 13)));
        }
    }

    private static void styleSolidButton(JButton button, Color bg, Color fg) {
        button.setFont(FONT_BUTTON);
        button.setOpaque(true);
        button.setFocusPainted(false);
        button.setMargin(new Insets(7, 14, 7, 14));
        applySolidButtonState(button, bg, fg);
        button.addPropertyChangeListener("enabled", evt -> applySolidButtonState(button, bg, fg));
    }

    private static void applySolidButtonState(JButton button, Color bg, Color fg) {
        if (button.isEnabled()) {
            button.setBackground(bg);
            button.setForeground(fg);
            button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            button.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(bg.darker(), 1),
                    BorderFactory.createEmptyBorder(6, 13, 6, 13)));
        } else {
            button.setBackground(new Color(226, 232, 240));
            button.setForeground(new Color(148, 163, 184));
            button.setCursor(Cursor.getDefaultCursor());
            button.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(BORDER_INPUT, 1),
                    BorderFactory.createEmptyBorder(6, 13, 6, 13)));
        }
    }

    public static void styleSidebarButton(JButton button, boolean active) {
        button.setFont(FONT_BODY_BOLD);
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setOpaque(true);
        button.setFocusPainted(false);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        button.setPreferredSize(new Dimension(210, 42));

        if (active) {
            button.setBackground(BG_SIDEBAR_ACTIVE);
            button.setForeground(Color.WHITE);
            button.setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createMatteBorder(0, 4, 0, 0, PRIMARY),
                    BorderFactory.createEmptyBorder(8, 14, 8, 12)));
        } else {
            button.setBackground(BG_SIDEBAR);
            button.setForeground(TEXT_SIDEBAR);
            button.setBorder(BorderFactory.createEmptyBorder(8, 18, 8, 12));
        }
    }

    public static Border createInputBorder() {
        return BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_INPUT, 1),
                BorderFactory.createEmptyBorder(6, 8, 6, 8));
    }

    public static JPanel createCardPanel() {
        JPanel panel = new JPanel();
        panel.setBackground(BG_CARD);
        panel.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(BORDER_LIGHT, 1),
                BorderFactory.createEmptyBorder(16, 16, 16, 16)));
        return panel;
    }

    public static JPanel createStatCard(String labelText, JLabel valueLabel, Color accentColor) {
        JPanel card = new JPanel();
        card.setLayout(new BoxLayout(card, BoxLayout.Y_AXIS));
        card.setBackground(BG_CARD);
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(3, 0, 0, 0, accentColor),
                BorderFactory.createCompoundBorder(
                        BorderFactory.createLineBorder(BORDER_LIGHT, 1),
                        BorderFactory.createEmptyBorder(12, 14, 12, 14))));

        JLabel title = new JLabel(labelText);
        title.setFont(FONT_SMALL);
        title.setForeground(TEXT_MUTED);

        valueLabel.setFont(FONT_KPI);
        valueLabel.setForeground(TEXT_PRIMARY);

        card.add(title);
        card.add(javax.swing.Box.createVerticalStrut(6));
        card.add(valueLabel);
        return card;
    }

    public static DefaultTableModel createReadOnlyTableModel(String... columnNames) {
        return new DefaultTableModel(columnNames, 0) {
            private static final long serialVersionUID = 1L;

            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
    }

    public static void styleTable(JTable table) {
        table.setFont(FONT_BODY);
        table.setRowHeight(32);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setShowHorizontalLines(true);
        table.setShowVerticalLines(false);
        table.setGridColor(BORDER_LIGHT);
        table.setFillsViewportHeight(true);
        table.setSelectionBackground(BG_SELECTION);
        table.setSelectionForeground(TEXT_PRIMARY);
        table.setIntercellSpacing(new Dimension(0, 0));
        installOverdueRenderer(table, row -> false);

        JTableHeader header = table.getTableHeader();
        header.setFont(FONT_BODY_BOLD);
        header.setBackground(BG_TABLE_HEADER);
        header.setForeground(TEXT_PRIMARY);
        header.setReorderingAllowed(false);
        header.setPreferredSize(new Dimension(header.getPreferredSize().width, 34));
    }

    /**
     * Installs a row renderer that highlights overdue rows in red while keeping
     * non-overdue rows clean and alternating.
     */
    public static void installOverdueRenderer(JTable table, java.util.function.IntPredicate isOverdueRow) {
        DefaultTableCellRenderer renderer = new DefaultTableCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public Component getTableCellRendererComponent(
                    JTable tbl, Object value, boolean isSelected, boolean hasFocus, int row, int column) {
                Component c = super.getTableCellRendererComponent(tbl, value, isSelected, hasFocus, row, column);
                int modelRow = tbl.convertRowIndexToModel(row);
                boolean overdue = isOverdueRow.test(modelRow);
                if (isSelected) {
                    c.setBackground(overdue ? new Color(252, 165, 165) : BG_SELECTION);
                    c.setForeground(overdue ? OVERDUE_FG : TEXT_PRIMARY);
                } else if (overdue) {
                    c.setBackground(OVERDUE_BG);
                    c.setForeground(OVERDUE_FG);
                } else {
                    c.setBackground(row % 2 == 0 ? Color.WHITE : BG_TABLE_ALT);
                    c.setForeground(TEXT_PRIMARY);
                }
                if (c instanceof JLabel) {
                    ((JLabel) c).setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
                }
                return c;
            }
        };
        table.setDefaultRenderer(Object.class, renderer);
    }

    public static String formatTk(int amount) {
        if (amount < 0) {
            return "-Tk " + Math.abs(amount);
        }
        return "Tk " + amount;
    }

    public static String formatSignedTk(int amount) {
        if (amount > 0) {
            return "+Tk " + amount;
        }
        if (amount < 0) {
            return "-Tk " + Math.abs(amount);
        }
        return "Tk 0";
    }

    public static String formatDailyRent(int dailyRent) {
        return dailyRent == 0 ? "Free (Tk 0)" : "Tk " + dailyRent + "/day";
    }

    public static String formatDate(LocalDate date) {
        return date == null ? "-" : date.toString();
    }

    public static void showError(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "BorrowBuddy - Notice", JOptionPane.ERROR_MESSAGE);
    }

    public static void showWarning(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "BorrowBuddy - Warning", JOptionPane.WARNING_MESSAGE);
    }

    public static void showInfo(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "BorrowBuddy", JOptionPane.INFORMATION_MESSAGE);
    }

    public static boolean confirm(Component parent, String message, String title) {
        int result = JOptionPane.showConfirmDialog(
                parent, message, title, JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE);
        return result == JOptionPane.YES_OPTION;
    }

    public static void bindEscapeToClose(JDialog dialog) {
        dialog.getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "CLOSE_DIALOG");
        dialog.getRootPane().getActionMap().put("CLOSE_DIALOG", new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                dialog.dispose();
            }
        });
    }
}
