package banking;

/**
 * Field rules for the GUI pages. Each method returns the error message, or null if the value is valid.
 */
class InputValidator {

    public static String checkClientId(String clientId) {
        if (clientId == null || clientId.isBlank()) {
            return "Client ID cannot be blank.";
        }
        if (!clientId.matches("ACC-[0-9]{4}")) {
            return "Invalid format. Expected format: ACC-XXXX.";
        }
        return null;
    }

    public static String checkPassword(String password) {
        if (password == null || password.length() < 4) {
            return "Password must be at least 4 characters long.";
        }
        if (password.length() > 8) {
            return "Password cannot exceed 8 characters.";
        }
        if (!password.matches("[A-Za-z0-9]+")) {
            return "Password must contain alphanumeric characters only.";
        }
        return null;
    }

    public static String checkRole(String role) {
        if ("Client".equals(role) || "Administrator".equals(role)) {
            return null;
        }
        return "Please select a user role.";
    }

    public static String checkAmount(String amount) {
        if (amount == null || amount.isBlank()) {
            return "Amount is required.";
        }
        if (!amount.matches("-?[0-9]{1,9}(\\.[0-9]+)?")) {
            return "Amount must be a number.";
        }
        if (Double.parseDouble(amount) <= 0) {
            return "Amount must be greater than zero.";
        }
        if (!amount.matches("[0-9]+(\\.[0-9]{1,2})?")) {
            return "Amount can have at most 2 decimal places.";
        }
        return null;
    }
}
