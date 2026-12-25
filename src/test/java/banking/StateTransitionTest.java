package banking;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;

/** State-based tests, built from the updated state diagram. */
class StateTransitionTest {

    private Account account(String status) {
        return new Account("ACC-1001", 1000.0, status);
    }

    /** All 16 state/trigger pairs. "-" means the transition is illegal and the state must not change. */
    @ParameterizedTest(name = "{0} + {1} -> {2}")
    @CsvSource({
        "Unverified, Verify, Verified",
        "Unverified, Violation, Suspended",
        "Unverified, AdminAction, Closed",
        "Unverified, Appeal, -",
        "Verified, Verify, -",
        "Verified, Violation, Suspended",
        "Verified, AdminAction, Closed",
        "Verified, Appeal, -",
        "Suspended, Verify, -",
        "Suspended, Violation, -",
        "Suspended, AdminAction, Closed",
        "Suspended, Appeal, Verified",
        "Closed, Verify, -",
        "Closed, Violation, -",
        "Closed, AdminAction, -",
        "Closed, Appeal, Suspended"
    })
    void transitionMatrix(String from, String trigger, String to) {
        Account account = account(from);
        boolean legal = !to.equals("-");
        assertEquals(legal, account.updateStatus(trigger));
        assertEquals(legal ? to : from, account.getStatus());
    }

    @Test
    void unknownTriggerIsIgnored() {
        Account account = account("Verified");
        assertFalse(account.updateStatus("Delete"));
        assertEquals("Verified", account.getStatus());
    }

    /** Which operations work in which state. */
    @ParameterizedTest(name = "{0}: deposit={1} withdraw={2} transfer={3}")
    @CsvSource({
        "Unverified, false, false, false",
        "Verified, true, true, true",
        "Suspended, true, false, false",
        "Closed, false, false, false"
    })
    void operationsPerState(String status, boolean deposit, boolean withdraw, boolean transfer) {
        assertEquals(deposit, account(status).deposit(100.0));
        assertEquals(withdraw, account(status).withdraw(100.0));
        assertEquals(transfer, account(status).transfer(
                new Account("ACC-1002", 0.0, "Verified"), 100.0, 1000.0));
    }

    /** Paths through the diagram: each one starts at Unverified and uses several transitions. */
    @ParameterizedTest(name = "{0} -> {1}")
    @CsvSource({
        "Verify Violation Appeal, Verified",
        "Violation AdminAction Appeal Appeal, Verified",
        "Verify AdminAction Appeal AdminAction, Closed",
        "Verify Violation AdminAction Verify, Closed",
        "Violation Appeal Violation Appeal, Verified"
    })
    void transitionSequences(String triggers, String finalState) {
        Account account = account("Unverified");
        for (String trigger : triggers.split(" ")) {
            account.updateStatus(trigger);
        }
        assertEquals(finalState, account.getStatus());
    }

    @Test
    void balanceIsKeptWhenAnAccountIsClosedAndReopened() {
        Account account = account("Suspended");
        account.updateStatus("AdminAction");
        assertFalse(account.deposit(50.0));
        account.updateStatus("Appeal");
        assertTrue(account.deposit(50.0));
        assertEquals(1050.0, account.getBalance());
    }

    @Test
    void statusCanBeSetDirectly() {
        Account account = account("Verified");
        account.setStatus("Closed");
        assertEquals("Closed", account.getStatus());
    }
}
