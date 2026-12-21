package borrowbox.model;

import borrowbox.exception.ValidationException;
import java.io.Serializable;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Abstract base class for all authenticated BorrowBuddy accounts.
 */
public abstract class User implements Serializable {
    private static final long serialVersionUID = 1L;

    private final String userId;
    private String name;
    private final String passwordHash;

    protected User(String userId, String name, String passwordHash) throws ValidationException {
        if (userId == null || userId.isBlank()) {
            throw new ValidationException("User ID cannot be empty.");
        }
        if (name == null || name.isBlank()) {
            throw new ValidationException("Name cannot be empty.");
        }
        if (passwordHash == null || passwordHash.isBlank()) {
            throw new ValidationException("Password hash cannot be empty.");
        }
        this.userId = userId.trim();
        this.name = name.trim();
        this.passwordHash = passwordHash;
    }

    public String getUserId() {
        return userId;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) throws ValidationException {
        if (name == null || name.isBlank()) {
            throw new ValidationException("Name cannot be empty.");
        }
        this.name = name.trim();
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public boolean matchesPasswordHash(String candidateHash) {
        return candidateHash != null && this.passwordHash.equals(candidateHash);
    }

    /**
     * Computes the lowercase SHA-256 hex digest of a raw password.
     */
    public static String hashPassword(String rawPassword) throws ValidationException {
        if (rawPassword == null || rawPassword.isEmpty()) {
            throw new ValidationException("Password cannot be empty.");
        }
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(rawPassword.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hashBytes.length * 2);
            for (byte b : hashBytes) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 algorithm unavailable in JRE.", e);
        }
    }

    public abstract String getRole();

    public boolean isAdmin() {
        return false;
    }
}
