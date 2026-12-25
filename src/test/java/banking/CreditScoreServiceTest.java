package banking;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

/** Section E (TDD): these tests were written before CreditScoreService existed. */
class CreditScoreServiceTest {

    // Rule 1: account state check

    @ParameterizedTest(name = "{0} account is rejected even with score 850")
    @ValueSource(strings = {"Closed", "Suspended", "Unverified"})
    void accountThatIsNotVerifiedIsRejected(String status) {
        assertFalse(CreditScoreService.isApproved(850, 100.0, status));
    }

    @Test
    @DisplayName("State is checked before the score range, so no exception for a closed account")
    void stateIsCheckedBeforeScoreRange() {
        assertFalse(CreditScoreService.isApproved(299, 100.0, "Closed"));
        assertFalse(CreditScoreService.isApproved(851, 100.0, "Suspended"));
    }

    // Rule 2: score range 300..850

    @ParameterizedTest(name = "score {0} is out of range")
    @ValueSource(ints = {-1, 0, 299, 851})
    void scoreOutsideRangeThrows(int score) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class,
                () -> CreditScoreService.isApproved(score, 100.0, "Verified"));
        assertEquals("Invalid credit score. Score must be between 300 and 850.", e.getMessage());
    }

    // Rule 3: $500 threshold and score 600

    @ParameterizedTest(name = "score {0}, amount {1} -> {2}")
    @CsvSource({
        "300, 500.00, true",
        "301, 500.00, true",
        "599, 499.99, true",
        "599, 500.00, true",
        "300, 500.01, false",
        "599, 500.01, false",
        "600, 500.01, true",
        "601, 500.01, true",
        "849, 1000.00, true",
        "850, 1000.00, true"
    })
    void thresholdAndScore(int score, double amount, boolean expected) {
        assertEquals(expected, CreditScoreService.isApproved(score, amount, "Verified"));
    }

    @Test
    void deniedMessageMatchesTheSpecification() {
        assertEquals("Transaction denied: Credit score below 600 threshold for high-value requests.",
                CreditScoreService.DENIED_MESSAGE);
    }

    @Test
    void highValueStartsAboveFiveHundred() {
        assertFalse(CreditScoreService.isHighValue(500.00));
        assertTrue(CreditScoreService.isHighValue(500.01));
    }
}
