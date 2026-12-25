package banking;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Handles the login page: field validation, then ID + password + role check.
 */
class LoginController {
    private final Map<String, String> passwords = new HashMap<>();
    private final Map<String, String> roles = new HashMap<>();

    public void addUser(String id, String password, String role) {
        passwords.put(id, password);
        roles.put(id, role);
    }

    /** Returns field name -> error message. An empty map means the login is accepted. */
    public Map<String, String> login(String id, String password, String role) {
        Map<String, String> errors = new LinkedHashMap<>();
        putIfError(errors, "clientId", InputValidator.checkClientId(id));
        putIfError(errors, "password", InputValidator.checkPassword(password));
        putIfError(errors, "role", InputValidator.checkRole(role));
        if (errors.isEmpty() && !(password.equals(passwords.get(id)) && role.equals(roles.get(id)))) {
            errors.put("form", "Wrong ID, password or role.");
        }
        return errors;
    }

    public static String pageFor(String role) {
        return role.equals("Administrator") ? "admin.html" : "dashboard.html";
    }

    private static void putIfError(Map<String, String> errors, String field, String message) {
        if (message != null) {
            errors.put(field, message);
        }
    }
}
