package borrowbox.data;

import borrowbox.exception.BorrowBoxException;
import borrowbox.exception.StorageException;
import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Handles atomic Java serialization to data/borrowbox.dat and safe recovery
 * when the data file is missing or unreadable.
 */
public class FileStorage {
    public static final Path DEFAULT_DATA_PATH = Paths.get("data", "borrowbox.dat");
    private static final DateTimeFormatter BACKUP_FORMAT = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final Path dataFile;

    /**
     * Outcome returned when loading the store at application startup.
     */
    public static final class LoadResult {
        private final DataStore store;
        private final String warningMessage;

        public LoadResult(DataStore store, String warningMessage) {
            this.store = store;
            this.warningMessage = warningMessage;
        }

        public DataStore getStore() {
            return store;
        }

        public String getWarningMessage() {
            return warningMessage;
        }
    }

    public FileStorage() {
        this(DEFAULT_DATA_PATH);
    }

    public FileStorage(Path dataFile) {
        this.dataFile = dataFile;
    }

    /**
     * Creates a storage instance that keeps data strictly in memory (for ServiceCheck).
     */
    public static FileStorage inMemoryOnly() {
        return new FileStorage(null);
    }

    public Path getDataFile() {
        return dataFile;
    }

    /**
     * Atomically writes the DataStore by serializing to a temporary sibling file first,
     * then replacing the target file.
     */
    public void save(DataStore store) throws StorageException {
        if (store == null) {
            throw new StorageException("Cannot save a null DataStore.");
        }
        if (dataFile == null) {
            return;
        }
        Path parent = dataFile.getParent();
        Path tempFile = dataFile.resolveSibling(dataFile.getFileName() + ".tmp");
        try {
            if (parent != null) {
                Files.createDirectories(parent);
            }
            try (ObjectOutputStream out = new ObjectOutputStream(
                    new BufferedOutputStream(Files.newOutputStream(tempFile)))) {
                out.writeObject(store);
                out.flush();
            }
            try {
                Files.move(tempFile, dataFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ignored) {
                Files.move(tempFile, dataFile, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException e) {
            try {
                Files.deleteIfExists(tempFile);
            } catch (IOException ignored) {
                // Best-effort cleanup of temp file.
            }
            throw new StorageException("Failed to save data to " + dataFile + ": " + e.getMessage(), e);
        }
    }

    /**
     * Loads the DataStore from disk, creating sample data if missing, or backing up
     * and recovering if the existing file cannot be read.
     */
    public LoadResult loadOrCreateSampleData() throws StorageException {
        if (dataFile == null) {
            return new LoadResult(createSampleStoreOrThrow(), null);
        }
        if (!Files.exists(dataFile)) {
            DataStore sampleStore = createSampleStoreOrThrow();
            save(sampleStore);
            return new LoadResult(sampleStore, null);
        }

        try (ObjectInputStream in = new ObjectInputStream(
                new BufferedInputStream(Files.newInputStream(dataFile)))) {
            Object raw = in.readObject();
            if (!(raw instanceof DataStore)) {
                throw new IOException("Unexpected object type in data file.");
            }
            DataStore loaded = (DataStore) raw;
            if (loaded.getUsers() == null || loaded.getItems() == null
                    || loaded.getRequests() == null || loaded.getRatings() == null
                    || loaded.getTransactions() == null) {
                throw new IOException("Serialized DataStore is incomplete.");
            }
            loaded.syncStudentRatings();
            for (borrowbox.model.Student student : loaded.getStudents()) {
                student.validateInvariants();
            }
            for (borrowbox.model.BorrowRequest request : loaded.getRequests()) {
                request.validateInvariants();
            }
            return new LoadResult(loaded, null);
        } catch (IOException | ClassNotFoundException | BorrowBoxException | RuntimeException readFailure) {
            Path backupFile = backupCorruptedFile(readFailure);
            DataStore freshStore = createSampleStoreOrThrow();
            save(freshStore);
            String warning = "The saved data file (" + dataFile + ") was unreadable and has been backed up to:\n"
                    + backupFile.toAbsolutePath()
                    + "\n\nBorrowBuddy has started with fresh sample data.";
            return new LoadResult(freshStore, warning);
        }
    }

    private Path backupCorruptedFile(Exception cause) throws StorageException {
        String timestamp = LocalDateTime.now().format(BACKUP_FORMAT);
        Path backupPath = dataFile.resolveSibling(dataFile.getFileName() + ".corrupt-" + timestamp + ".bak");
        try {
            Files.move(dataFile, backupPath, StandardCopyOption.REPLACE_EXISTING);
            return backupPath;
        } catch (IOException moveError) {
            throw new StorageException(
                    "Data file was unreadable (" + cause.getMessage()
                            + ") and could not be backed up: " + moveError.getMessage(),
                    moveError);
        }
    }

    private DataStore createSampleStoreOrThrow() throws StorageException {
        try {
            return SampleData.createDefaultStore();
        } catch (BorrowBoxException e) {
            throw new StorageException("Failed to initialize sample data: " + e.getMessage(), e);
        }
    }
}
