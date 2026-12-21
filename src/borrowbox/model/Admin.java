package borrowbox.model;

import borrowbox.exception.ValidationException;

/**
 * Campus administrator account with oversight and moderation privileges.
 */
public class Admin extends User {
    private static final long serialVersionUID = 1L;

    public Admin(String adminId, String name, String passwordHash) throws ValidationException {
        super(adminId, name, passwordHash);
    }

    @Override
    public String getRole() {
        return "Admin";
    }

    @Override
    public boolean isAdmin() {
        return true;
    }
}
