package banking;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;

/** Black-box: equivalence partitioning. One representative value per partition. */
class EquivalenceTest {

    private Account account(String status) {
        return new Account("ACC-1001", 1000.0, status);
    }

    @ParameterizedTest(name = "deposit {0} -> {1}")
    @CsvSource({
        "200, true, 1200",
        "0, false, 1000",
        "-50, false, 1000",
        "NaN, false, 1000",
        "Infinity, false, 1000"
    })
    void depositAmountPartitions(double amount, boolean accepted, double balanceAfter) {
        Account account = account("Verified");
        assertEquals(accepted, account.deposit(amount));
        assertEquals(balanceAfter, account.getBalance());
    }

    @ParameterizedTest(name = "withdraw {0} from 1000 -> {1}")
    @CsvSource({
        "200, true, 800",
        "0, false, 1000",
        "-50, false, 1000",
        "1500, false, 1000",
        "NaN, false, 1000"
    })
    void withdrawAmountPartitions(double amount, boolean accepted, double balanceAfter) {
        Account account = account("Verified");
        assertEquals(accepted, account.withdraw(amount));
        assertEquals(balanceAfter, account.getBalance());
    }

    @ParameterizedTest(name = "transfer {0} from 5000 -> {1}")
    @CsvSource({
        "200, true, 4800, 200",
        "0, false, 5000, 0",
        "-50, false, 5000, 0",
        "1500, false, 5000, 0"
    })
    void transferAmountPartitions(double amount, boolean accepted, double sourceAfter, double targetAfter) {
        Account source = new Account("ACC-1001", 5000.0, "Verified");
        Account target = new Account("ACC-1002", 0.0, "Verified");
        assertEquals(accepted, source.transfer(target, amount, 1000.0));
        assertEquals(sourceAfter, source.getBalance());
        assertEquals(targetAfter, target.getBalance());
    }

    @ParameterizedTest(name = "transfer to a {0} account -> {1}")
    @CsvSource({"Verified, true", "Suspended, true", "Unverified, false", "Closed, false"})
    void transferTargetPartitions(String targetStatus, boolean accepted) {
        Account source = account("Verified");
        Account target = new Account("ACC-1002", 0.0, targetStatus);
        assertEquals(accepted, source.transfer(target, 100.0, 1000.0));
        assertEquals(accepted ? 900.0 : 1000.0, source.getBalance());
        assertEquals(accepted ? 100.0 : 0.0, target.getBalance());
    }

    @Test
    void transferWithoutARealTargetIsRejected() {
        Account source = account("Verified");
        assertFalse(source.transfer(null, 100.0, 1000.0));
        assertFalse(source.transfer(source, 100.0, 1000.0));
        assertEquals(1000.0, source.getBalance());
    }

    @ParameterizedTest(name = "amount field \"{0}\" -> {1}")
    @CsvSource(nullValues = "null", value = {
        "100, null",
        "99.5, null",
        "99.55, null",
        "'', Amount is required.",
        "abc, Amount must be a number.",
        "NaN, Amount must be a number.",
        "1e3, Amount must be a number.",
        "12345678901, Amount must be a number.",
        "0, Amount must be greater than zero.",
        "-5, Amount must be greater than zero.",
        "1.005, Amount can have at most 2 decimal places."
    })
    void amountFieldPartitions(String text, String expectedError) {
        assertEquals(expectedError, InputValidator.checkAmount(text));
    }

    @Test
    void missingAmountIsReported() {
        assertEquals("Amount is required.", InputValidator.checkAmount(null));
    }
}
