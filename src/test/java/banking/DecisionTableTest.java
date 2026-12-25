package banking;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;

/** Black-box: decision tables. One row per rule (R1, R2, ...) of the tables in the report. */
class DecisionTableTest {
    private static final String LIMIT_MESSAGE =
            "Transfer failed: Check status, balance, or transfer limit ($1,000.00)";

    /** Rules for a transfer through the controller. */
    @ParameterizedTest(name = "{0}: {1}, balance {2}, amount {3}, score {4} -> {5}")
    @CsvSource({
        "R1, Unverified, 2000, 100, 700, LIMIT",
        "R2, Suspended, 2000, 100, 700, LIMIT",
        "R3, Closed, 2000, 100, 700, LIMIT",
        "R4, Verified, 2000, 0, 700, LIMIT",
        "R5, Verified, 2000, 1000.01, 700, LIMIT",
        "R6, Verified, 100, 200, 700, LIMIT",
        "R7, Verified, 2000, 800, 599, DENIED",
        "R8, Verified, 2000, 800, 600, OK",
        "R9, Verified, 2000, 500, 599, OK"
    })
    void transferRules(String rule, String status, double balance, double amount, int score, String expected) {
        AccountService service = new AccountService();
        service.addAccount(new Account("ACC-1001", "Source", balance, status, score));
        service.addAccount(new Account("ACC-1002", "Target", 0.0, "Verified", 700));
        ClientController controller = new ClientController(service);

        String message = controller.handleTransfer("ACC-1001", "ACC-1002", amount);

        boolean ok = expected.equals("OK");
        String expectedMessage = ok ? "Transfer successful"
                : expected.equals("DENIED") ? CreditScoreService.DENIED_MESSAGE : LIMIT_MESSAGE;
        assertEquals(expectedMessage, message);
        assertEquals(ok ? balance - amount : balance, service.findAccount("ACC-1001").getBalance());
        assertEquals(ok ? amount : 0.0, service.findAccount("ACC-1002").getBalance());
    }

    /** Rules for the login form: ID valid, password valid, role selected, credentials match. */
    @ParameterizedTest(name = "{0}: id={1} password={2} role={3} -> {4}")
    @CsvSource(nullValues = "null", value = {
        "R1, ACC-1001, 1234, Client, ''",
        "R2, '', 1234, Client, clientId",
        "R3, ACC-1001, 12, Client, password",
        "R4, ACC-1001, 1234, null, role",
        "R5, '', '', null, clientId+password+role",
        "R6, ACC-1001, 9999, Client, form",
        "R7, ACC-1001, 1234, Administrator, form",
        "R8, ACC-7777, 1234, Client, form"
    })
    void loginRules(String rule, String id, String password, String role, String fieldsWithErrors) {
        LoginController login = new LoginController();
        login.addUser("ACC-1001", "1234", "Client");
        assertEquals(fieldsWithErrors, String.join("+", login.login(id, password, role).keySet()));
    }
}
