package borrowbox.ui;

import borrowbox.data.DataStore;
import borrowbox.data.FileStorage;
import borrowbox.service.AuthService;
import borrowbox.service.BorrowService;
import borrowbox.service.ItemService;
import borrowbox.service.RatingService;
import borrowbox.service.WalletService;
import java.awt.Frame;
import java.util.function.Function;

/**
 * Shared service container passed across Swing frames, panels, and dialogs.
 * UI classes interact exclusively with these services and never mutate DataStore lists directly.
 */
public class AppContext {
    private final AuthService authService;
    private final ItemService itemService;
    private final BorrowService borrowService;
    private final WalletService walletService;
    private final RatingService ratingService;
    private Runnable chromeRefreshListener;
    private Function<Frame, Boolean> depositLauncher;

    public AppContext(DataStore store, FileStorage storage) {
        this.authService = new AuthService(store, storage);
        this.itemService = new ItemService(store, storage);
        this.borrowService = new BorrowService(store, storage);
        this.walletService = new WalletService(store, storage);
        this.ratingService = new RatingService(store, storage);
    }

    public AuthService getAuthService() {
        return authService;
    }

    public ItemService getItemService() {
        return itemService;
    }

    public BorrowService getBorrowService() {
        return borrowService;
    }

    public WalletService getWalletService() {
        return walletService;
    }

    public RatingService getRatingService() {
        return ratingService;
    }

    public void setChromeRefreshListener(Runnable listener) {
        this.chromeRefreshListener = listener;
    }

    public void notifyStateChanged() {
        if (chromeRefreshListener != null) {
            chromeRefreshListener.run();
        }
    }

    public void setDepositLauncher(Function<Frame, Boolean> launcher) {
        this.depositLauncher = launcher;
    }

    public boolean canOpenDepositDialog() {
        return depositLauncher != null;
    }

    public boolean openDepositDialog(Frame parent) {
        if (depositLauncher == null) {
            return false;
        }
        return Boolean.TRUE.equals(depositLauncher.apply(parent));
    }
}
