package borrowbox.service;

import borrowbox.data.DataStore;
import borrowbox.data.FileStorage;
import borrowbox.exception.AuthenticationException;
import borrowbox.exception.BorrowBoxException;
import borrowbox.exception.ValidationException;
import borrowbox.model.Student;
import borrowbox.model.User;
import java.util.ArrayList;

/**
 * Handles authentication, student registration (starting at Tk 0), session state, and user lookups.
 */
public class AuthService {
    private final DataStore store;
    private final FileStorage storage;
    private User currentUser;

    public AuthService(DataStore store, FileStorage storage) {
        this.store = store;
        this.storage = storage;
    }

    /**
     * Authenticates a student or admin using SHA-256 password verification.
     */
    public User login(String userId, String rawPassword)
            throws ValidationException, AuthenticationException {
        if (userId == null || userId.isBlank()) {
            throw new ValidationException("User ID is required.");
        }
        if (rawPassword == null || rawPassword.isEmpty()) {
            throw new ValidationException("Password is required.");
        }

        User user = store.findUserById(userId.trim());
        String candidateHash = User.hashPassword(rawPassword);
        if (user == null || !user.matchesPasswordHash(candidateHash)) {
            throw new AuthenticationException("Invalid user ID or password.");
        }
        this.currentUser = user;
        return user;
    }

    /**
     * Registers a new student account starting at Tk 0 with a validated 11-digit phone number.
     */
    public Student registerStudent(String name, String studentId, String phoneNumber, String rawPassword)
            throws BorrowBoxException {
        if (name == null || name.isBlank()) {
            throw new ValidationException("Full name is required.");
        }
        if (studentId == null || studentId.isBlank()) {
            throw new ValidationException("Student ID is required.");
        }
        String cleanId = studentId.trim();
        if (cleanId.contains(" ")) {
            throw new ValidationException("Student ID cannot contain spaces.");
        }
        if ("admin".equalsIgnoreCase(cleanId)) {
            throw new AuthenticationException("Student ID 'admin' is reserved.");
        }
        String cleanPhone = phoneNumber == null ? "" : phoneNumber.trim();
        if (!cleanPhone.matches("\\d{11}")) {
            throw new ValidationException("Phone number must be exactly 11 digits.");
        }
        if (rawPassword == null || rawPassword.length() < 4) {
            throw new ValidationException("Password must be at least 4 characters.");
        }
        if (store.findUserById(cleanId) != null) {
            throw new AuthenticationException("Student ID '" + cleanId + "' is already registered.");
        }

        String passwordHash = User.hashPassword(rawPassword);
        Student student = new Student(cleanId, name.trim(), cleanPhone, passwordHash);
        store.addUser(student);
        storage.save(store);
        return student;
    }

    /**
     * Registers a new student account and immediately sets it as the logged-in session user.
     */
    public Student registerAndLogin(String name, String studentId, String phoneNumber, String rawPassword)
            throws BorrowBoxException {
        Student student = registerStudent(name, studentId, phoneNumber, rawPassword);
        this.currentUser = student;
        return student;
    }

    /**
     * Clears the current authenticated session.
     */
    public void logout() {
        this.currentUser = null;
    }

    /**
     * Returns the currently authenticated user, or null if signed out.
     */
    public User getCurrentUser() {
        return currentUser;
    }

    /**
     * Returns the currently authenticated student, throwing if signed out or admin.
     */
    public Student requireCurrentStudent() throws AuthenticationException {
        Student student = Student.fromUser(currentUser);
        if (student == null) {
            throw new AuthenticationException("Please log in with a student account to perform this action.");
        }
        return student;
    }

    /**
     * Ensures the current session belongs to an admin account.
     */
    public void requireAdmin() throws AuthenticationException {
        if (currentUser == null || !currentUser.isAdmin()) {
            throw new AuthenticationException("Admin privileges are required for this action.");
        }
    }

    /**
     * Finds a user (student or admin) by ID, or returns null.
     */
    public User findUserById(String userId) {
        return store.findUserById(userId);
    }

    /**
     * Finds a student by ID, or returns null.
     */
    public Student findStudentById(String studentId) {
        return store.findStudentById(studentId);
    }

    /**
     * Returns a defensive copy of all registered student accounts.
     */
    public ArrayList<Student> getAllStudents() {
        return store.getStudents();
    }
}
