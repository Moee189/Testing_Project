package banking;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

/** Integration tests: top-down with a stub, then bottom-up with the real classes. */
class IntegrationTest {

    /** Stub: replaces the service layer and returns a fixed answer. */
    private static class AccountServiceStub extends AccountService {
        private final boolean answer;
        private String lastCall = "";

        AccountServiceStub(boolean answer) {
            this.answer = answer;
        }

        @Override
        public Account findAccount(String accountNumber) {
            return null;
        }

        @Override
        public boolean processDeposit(String accountNumber, double amount) {
            lastCall = "deposit " + accountNumber + " " + amount;
            return answer;
        }

        @Override
        public boolean processWithdrawal(String accountNumber, double amount) {
            lastCall = "withdraw " + accountNumber + " " + amount;
            return answer;
        }
    }

    /** A clock that the test can move forward. */
    private static class TestClock extends Clock {
        private Instant now = Instant.parse("2026-12-20T10:00:00Z");

        void addHours(int hours) {
            now = now.plusSeconds(hours * 3600L);
        }

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }
    }

    @Nested
    @DisplayName("Top-down: ClientController with a stubbed AccountService")
    class TopDown {

        @Test
        void successIsTranslatedToSuccessMessages() {
            AccountServiceStub stub = new AccountServiceStub(true);
            ClientController controller = new ClientController(stub);
            assertEquals("Deposit successful", controller.handleDeposit("ACC-1001", 50.0));
            assertEquals("deposit ACC-1001 50.0", stub.lastCall);
            assertEquals("Withdrawal successful", controller.handleWithdrawal("ACC-1001", 20.0));
            assertEquals("withdraw ACC-1001 20.0", stub.lastCall);
        }

        @Test
        void failureIsTranslatedToFailureMessages() {
            ClientController controller = new ClientController(new AccountServiceStub(false));
            assertEquals("Deposit failed: Invalid amount or account closed",
                    controller.handleDeposit("ACC-1001", 50.0));
            assertEquals("Withdrawal failed: Insufficient funds, suspended/closed account, or invalid amount",
                    controller.handleWithdrawal("ACC-1001", 50.0));
            assertEquals("Transfer failed: Account not found",
                    controller.handleTransfer("ACC-1001", "ACC-1002", 50.0));
        }
    }

    @Nested
    @DisplayName("Bottom-up: Account + AccountService")
    class ServiceLevel {
        private final AccountService service = new AccountService();

        @BeforeEach
        void addAccounts() {
            service.addAccount(new Account("ACC-1001", 100.0, "Verified"));
            service.addAccount(new Account("ACC-1002", 100.0, "Closed"));
        }

        @Test
        void depositAndWithdrawalReachTheRightAccount() {
            assertTrue(service.processDeposit("ACC-1001", 50.0));
            assertTrue(service.processWithdrawal("ACC-1001", 30.0));
            assertEquals(120.0, service.findAccount("ACC-1001").getBalance());
            assertFalse(service.processDeposit("ACC-1002", 50.0));
            assertFalse(service.processWithdrawal("ACC-1002", 50.0));
            assertEquals(100.0, service.findAccount("ACC-1002").getBalance());
        }

        @Test
        void unknownAccountIsRejected() {
            assertNull(service.findAccount("ACC-9999"));
            assertFalse(service.processDeposit("ACC-9999", 50.0));
            assertFalse(service.processWithdrawal("ACC-9999", 50.0));
        }

        @Test
        void registerCreatesAnUnverifiedAccount() {
            Account account = service.register("ACC-2001", "New Client", 650);
            assertSame(account, service.findAccount("ACC-2001"));
            assertEquals("Unverified", account.getStatus());
            assertEquals("New Client", account.getOwnerName());
            assertEquals(650, account.getCreditScore());
            assertEquals(3, service.getAccounts().size());
        }

        @Test
        void registerRejectsInvalidData() {
            assertNull(service.register("2001", "New Client", 650));
            assertNull(service.register("ACC-2001", " ", 650));
            assertNull(service.register("ACC-1001", "Duplicate", 650));
            assertEquals(2, service.getAccounts().size());
        }
    }

    @Nested
    @DisplayName("Bottom-up: all classes together")
    class ControllerLevel {
        private final TestClock clock = new TestClock();
        private final AccountService service = new AccountService();
        private final ClientController client = new ClientController(service, clock);
        private final AdminController admin = new AdminController(service);

        @BeforeEach
        void addAccounts() {
            service.addAccount(new Account("ACC-1001", "John Doe", 5000.0, "Verified", 720));
            service.addAccount(new Account("ACC-1002", "Sara Adel", 5000.0, "Verified", 599));
            service.addAccount(new Account("ACC-1003", "Bad Score", 5000.0, "Verified", 900));
        }

        @Test
        void dailyLimitCountsAllTransfersOfTheDay() {
            assertEquals("Transfer successful", client.handleTransfer("ACC-1001", "ACC-1002", 600.0));
            assertEquals(400.0, client.remainingTransferLimit("ACC-1001"));
            assertEquals("Transfer failed: Check status, balance, or transfer limit ($1,000.00)",
                    client.handleTransfer("ACC-1001", "ACC-1002", 400.01));
            assertEquals("Transfer successful", client.handleTransfer("ACC-1001", "ACC-1002", 400.0));
            assertEquals(0.0, client.remainingTransferLimit("ACC-1001"));
            assertEquals(1000.0, client.remainingTransferLimit("ACC-1002"));
        }

        @Test
        void dailyLimitStartsAgainTheNextDay() {
            client.handleTransfer("ACC-1001", "ACC-1002", 1000.0);
            clock.addHours(13); // 23:00, still the same day
            assertEquals(0.0, client.remainingTransferLimit("ACC-1001"));
            clock.addHours(1);  // 00:00 the next day
            assertEquals(1000.0, client.remainingTransferLimit("ACC-1001"));
            assertEquals("Transfer successful", client.handleTransfer("ACC-1001", "ACC-1002", 1000.0));
        }

        @Test
        void highValueWithdrawalNeedsAGoodCreditScore() {
            assertEquals("Withdrawal successful", client.handleWithdrawal("ACC-1001", 500.01));
            assertEquals("Withdrawal successful", client.handleWithdrawal("ACC-1002", 500.0));
            assertEquals(CreditScoreService.DENIED_MESSAGE, client.handleWithdrawal("ACC-1002", 500.01));
            assertEquals(4500.0, service.findAccount("ACC-1002").getBalance());
        }

        @Test
        void invalidCreditScoreStopsTheTransaction() {
            assertEquals(CreditScoreService.INVALID_SCORE_MESSAGE, client.handleWithdrawal("ACC-1003", 10.0));
            assertEquals(CreditScoreService.INVALID_SCORE_MESSAGE,
                    client.handleTransfer("ACC-1003", "ACC-1001", 10.0));
            assertEquals(5000.0, service.findAccount("ACC-1003").getBalance());
        }

        @Test
        void loanRequest() {
            String invalid = "Loan failed: Invalid amount or account not verified";
            assertEquals("Loan request approved", client.handleLoanRequest("ACC-1001", 3000.0));
            assertEquals(CreditScoreService.DENIED_MESSAGE, client.handleLoanRequest("ACC-1002", 3000.0));
            assertEquals(invalid, client.handleLoanRequest("ACC-1001", 0.0));
            assertEquals(invalid, client.handleLoanRequest("ACC-9999", 100.0));
            admin.handleTransition("ACC-1001", "Violation");
            assertEquals(invalid, client.handleLoanRequest("ACC-1001", 100.0));
        }

        @Test
        void transferToOrFromAnUnknownAccount() {
            assertEquals("Transfer failed: Account not found",
                    client.handleTransfer("ACC-9999", "ACC-1001", 10.0));
            assertEquals("Transfer failed: Account not found",
                    client.handleTransfer("ACC-1001", "ACC-9999", 10.0));
        }

        @Test
        void statementListsOnlySuccessfulTransactions() {
            client.handleDeposit("ACC-1001", 1500.0);
            client.handleWithdrawal("ACC-1001", 20.5);
            client.handleWithdrawal("ACC-1001", 99999.0);
            client.handleTransfer("ACC-1001", "ACC-1002", 100.0);
            assertEquals(List.of("Deposit: $1,500.00", "Withdrawal: $20.50", "Transfer to ACC-1002: $100.00"),
                    client.getStatement("ACC-1001"));
            assertEquals(List.of("Transfer from ACC-1001: $100.00"), client.getStatement("ACC-1002"));
        }

        @Test
        void suspensionByTheAdminLocksTheClient() {
            assertEquals("Status updated: ACC-1001 is now Suspended",
                    admin.handleTransition("ACC-1001", "Violation"));
            assertTrue(client.handleWithdrawal("ACC-1001", 10.0).startsWith("Withdrawal failed"));
            assertEquals("Deposit successful", client.handleDeposit("ACC-1001", 10.0));
            admin.handleTransition("ACC-1001", "Appeal");
            assertEquals("Withdrawal successful", client.handleWithdrawal("ACC-1001", 10.0));
        }

        @Test
        void illegalTransitionIsBlockedAndLogged() {
            assertTrue(admin.isAllowed("ACC-1001", "Violation"));
            assertFalse(admin.isAllowed("ACC-1001", "Appeal"));
            assertFalse(admin.isAllowed("ACC-9999", "Verify"));
            admin.handleTransition("ACC-1001", "Violation");
            assertEquals("Action blocked: Verify is not allowed for a Suspended account",
                    admin.handleTransition("ACC-1001", "Verify"));
            assertEquals("Action failed: Account not found", admin.handleTransition("ACC-9999", "Verify"));
            assertEquals(List.of("ACC-1001: Violation (Verified -> Suspended)",
                    "ACC-1001: Verify blocked (account is Suspended)"), admin.getAuditLog());
        }
    }
}
