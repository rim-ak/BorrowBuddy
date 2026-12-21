package borrowbox.ui;

/**
 * Implemented by every Swing page panel so MainFrame refreshes data on every tab visit.
 */
public interface Refreshable {
    void refreshData();
}
