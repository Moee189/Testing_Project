package banking;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;

/** Black-box: boundary value analysis. Values just below, on and just above each limit. */
class BoundaryTest {

    @ParameterizedTest(name = "deposit {0} -> {1}")
    @CsvSource({"-0.01, false", "0.00, false", "0.01, true"})
    void depositAroundZero(double amount, boolean accepted) {
        assertEquals(accepted, new Account("ACC-1001", 100.0, "Verified").deposit(amount));
    }

    @ParameterizedTest(name = "withdraw {0} from 500 -> {1}")
    @CsvSource({"0.00, false", "0.01, true", "499.99, true", "500.00, true", "500.01, false"})
    void withdrawAroundZeroAndBalance(double amount, boolean accepted) {
        assertEquals(accepted, new Account("ACC-1001", 500.0, "Verified").withdraw(amount));
    }

    @ParameterizedTest(name = "transfer {0} with limit 1000 -> {1}")
    @CsvSource({"0.00, false", "0.01, true", "999.99, true", "1000.00, true", "1000.01, false"})
    void transferAroundZeroAndLimit(double amount, boolean accepted) {
        Account source = new Account("ACC-1001", 5000.0, "Verified");
        Account target = new Account("ACC-1002", 0.0, "Verified");
        assertEquals(accepted, source.transfer(target, amount, 1000.0));
    }

    @ParameterizedTest(name = "transfer {0} from a balance of 300 -> {1}")
    @CsvSource({"299.99, true", "300.00, true", "300.01, false"})
    void transferAroundBalance(double amount, boolean accepted) {
        Account source = new Account("ACC-1001", 300.0, "Verified");
        Account target = new Account("ACC-1002", 0.0, "Verified");
        assertEquals(accepted, source.transfer(target, amount, 1000.0));
    }

    @ParameterizedTest(name = "password of {0} characters -> {1}")
    @CsvSource(nullValues = "null", value = {
        "3, Password must be at least 4 characters long.",
        "4, null",
        "5, null",
        "7, null",
        "8, null",
        "9, Password cannot exceed 8 characters."
    })
    void passwordLength(int length, String expectedError) {
        assertEquals(expectedError, InputValidator.checkPassword("a".repeat(length)));
    }

    @ParameterizedTest(name = "client ID {0} -> valid: {1}")
    @CsvSource({"ACC-100, false", "ACC-0000, true", "ACC-1001, true", "ACC-9999, true", "ACC-10011, false"})
    void clientIdLength(String id, boolean valid) {
        assertEquals(valid, InputValidator.checkClientId(id) == null);
    }
}
