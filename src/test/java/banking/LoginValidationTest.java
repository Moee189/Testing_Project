package banking;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;

/** Black-box: field rules and exact error messages of the login page. */
class LoginValidationTest {

    @ParameterizedTest(name = "blank client ID \"{0}\"")
    @NullSource
    @ValueSource(strings = {"", "   "})
    void blankClientId(String id) {
        assertEquals("Client ID cannot be blank.", InputValidator.checkClientId(id));
    }

    @ParameterizedTest(name = "wrong format \"{0}\"")
    @ValueSource(strings = {"1001", "acc-1001", "ACC1001", "ACC-10A1", "XYZ-1001", " ACC-1001"})
    void wrongClientIdFormat(String id) {
        assertEquals("Invalid format. Expected format: ACC-XXXX.", InputValidator.checkClientId(id));
    }

    @ParameterizedTest(name = "password \"{0}\" has a character that is not allowed")
    @ValueSource(strings = {"12_34", "pass!", "ab cd"})
    void passwordWithSpecialCharacters(String password) {
        assertEquals("Password must contain alphanumeric characters only.", InputValidator.checkPassword(password));
    }

    @Test
    void missingPassword() {
        assertEquals("Password must be at least 4 characters long.", InputValidator.checkPassword(null));
    }

    @ParameterizedTest(name = "role \"{0}\"")
    @NullSource
    @ValueSource(strings = {"", "Manager"})
    void roleNotSelected(String role) {
        assertEquals("Please select a user role.", InputValidator.checkRole(role));
    }

    @Test
    void eachRoleGoesToItsOwnPage() {
        assertNull(InputValidator.checkRole("Client"));
        assertNull(InputValidator.checkRole("Administrator"));
        assertEquals("dashboard.html", LoginController.pageFor("Client"));
        assertEquals("admin.html", LoginController.pageFor("Administrator"));
    }

    @Test
    void wrongCredentialsMessage() {
        assertEquals("Wrong ID, password or role.",
                new LoginController().login("ACC-1001", "1234", "Client").get("form"));
    }
}
