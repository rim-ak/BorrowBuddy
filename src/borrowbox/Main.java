package borrowbox;

import borrowbox.data.FileStorage;
import borrowbox.data.FileStorage.LoadResult;
import borrowbox.exception.StorageException;
import borrowbox.ui.AppContext;
import borrowbox.ui.LoginFrame;
import borrowbox.ui.Theme;
import javax.swing.SwingUtilities;

/**
 * Application entry point launching BorrowBuddy on the Swing Event Dispatch Thread.
 */
public final class Main {
    private Main() {
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            Theme.applyLookAndFeel();
            FileStorage storage = new FileStorage();
            try {
                LoadResult loaded = storage.loadOrCreateSampleData();
                AppContext context = new AppContext(loaded.getStore(), storage);
                LoginFrame loginFrame = new LoginFrame(context);
                loginFrame.setVisible(true);
                if (loaded.getWarningMessage() != null) {
                    Theme.showWarning(loginFrame, loaded.getWarningMessage());
                }
            } catch (StorageException ex) {
                Theme.showError(null, "Unable to initialize BorrowBuddy storage:\n" + ex.getMessage());
            }
        });
    }
}
