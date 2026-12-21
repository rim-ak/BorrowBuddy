import data.FileStorage;
import data.FileStorage.LoadResult;
import exception.StorageException;
import ui.AppContext;
import ui.LoginFrame;
import ui.Theme;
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
