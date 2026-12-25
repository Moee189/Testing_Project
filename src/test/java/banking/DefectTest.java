package banking;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.*;

/**
 * One test per defect found in the code we were given.
 * They all fail on that code (mvn clean test -Poriginal) and pass on our version.
 */
class DefectTest {

    private final AccountService service = new AccountService();
    private final ClientController controller = new ClientController(service);

    private Account add(String number, double balance, String status) {
        Account account = new Account(number, balance, status);
        service.addAccount(account);
        return account;
    }

    @Test
    @DisplayName("D1: an Unverified account can deposit")
    void unverifiedDeposit() {
        assertFalse(add("ACC-1001", 100.0, "Unverified").deposit(50.0));
    }

    @Test
    @DisplayName("D2: an Unverified account can withdraw and transfer")
    void unverifiedWithdrawAndTransfer() {
        Account account = add("ACC-1001", 100.0, "Unverified");
        assertFalse(account.withdraw(10.0));
        assertFalse(account.transfer(add("ACC-1002", 0.0, "Verified"), 10.0, 1000.0));
    }

    @Test
    @DisplayName("D3: the transfer limit is per transaction only, not per day")
    void dailyLimitIsNotCounted() {
        add("ACC-1001", 5000.0, "Verified");
        add("ACC-1002", 0.0, "Verified");
        controller.handleTransfer("ACC-1001", "ACC-1002", 900.0);
        controller.handleTransfer("ACC-1001", "ACC-1002", 900.0);
        assertEquals(900.0, service.findAccount("ACC-1002").getBalance());
    }

    @Test
    @DisplayName("D4: the transfer error shows $1000.0 instead of $1,000.00")
    void limitMessageFormat() {
        add("ACC-1001", 5000.0, "Verified");
        add("ACC-1002", 0.0, "Verified");
        assertEquals("Transfer failed: Check status, balance, or transfer limit ($1,000.00)",
                controller.handleTransfer("ACC-1001", "ACC-1002", 1000.01));
    }

    @Test
    @DisplayName("D5: withdrawing NaN is accepted and destroys the balance")
    void withdrawNaN() {
        Account account = add("ACC-1001", 100.0, "Verified");
        assertFalse(account.withdraw(Double.NaN));
        assertEquals(100.0, account.getBalance());
    }

    @Test
    @DisplayName("D6: after depositing 0.70 and 0.10 the client cannot withdraw 0.80")
    void balanceIsNotRounded() {
        Account account = add("ACC-1001", 0.0, "Verified");
        account.deposit(0.70);
        account.deposit(0.10);
        assertTrue(account.withdraw(0.80));
    }

    @Test
    @DisplayName("D7: a transfer to the same account is reported as successful")
    void transferToSelf() {
        Account account = add("ACC-1001", 100.0, "Verified");
        assertFalse(account.transfer(account, 10.0, 1000.0));
    }

    @Test
    @DisplayName("D8: Violation does nothing on an Unverified account")
    void violationFromUnverified() {
        Account account = add("ACC-1001", 0.0, "Unverified");
        account.updateStatus("Violation");
        assertEquals("Suspended", account.getStatus());
    }

    @Test
    @DisplayName("D9: Appeal does nothing on a Closed account")
    void appealFromClosed() {
        Account account = add("ACC-1001", 0.0, "Closed");
        account.updateStatus("Appeal");
        assertEquals("Suspended", account.getStatus());
    }
}
