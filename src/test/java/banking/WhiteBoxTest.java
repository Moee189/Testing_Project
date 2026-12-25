package banking;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;

/** White-box tests of TransactionProcessor.validateTransactionMetrics, taken from its control flow graph. */
class WhiteBoxTest {

    private boolean validate(double amount, String status, int score) {
        return TransactionProcessor.validateTransactionMetrics(amount, 1000.0, status, score);
    }

    /** Basis paths: 6 simple conditions + 1 = 7 independent paths. */
    @ParameterizedTest(name = "{0}: status={1} amount={2} score={3} -> {4}")
    @CsvSource({
        "P1, Closed, 50, 700, false",
        "P2, Verified, 0, 700, false",
        "P3, Suspended, 150, 700, false",
        "P4, Suspended, 50, 700, true",
        "P5, Verified, 600, 500, false",
        "P6, Verified, 200, 500, true",
        "P7, Verified, 600, 700, true"
    })
    void basisPaths(String path, String status, double amount, int score, boolean expected) {
        assertEquals(expected, validate(amount, status, score));
    }

    /** MC/DC for: status is Suspended && amount > 100 */
    @ParameterizedTest(name = "Suspended={0}, amount>100={1} -> rejected={2}")
    @CsvSource({"true, true, true", "true, false, false", "false, true, false"})
    void mcdcSuspendedDecision(boolean suspended, boolean large, boolean rejected) {
        assertEquals(!rejected, validate(large ? 150 : 50, suspended ? "Suspended" : "Verified", 700));
    }

    /** MC/DC for: creditScore < 600 && amount > 500 */
    @ParameterizedTest(name = "score<600={0}, amount>500={1} -> rejected={2}")
    @CsvSource({"true, true, true", "true, false, false", "false, true, false"})
    void mcdcCreditDecision(boolean lowScore, boolean large, boolean rejected) {
        assertEquals(!rejected, validate(large ? 600 : 200, "Verified", lowScore ? 500 : 700));
    }

    /** Values exactly on each condition's limit. Added to kill the boundary mutants. */
    @ParameterizedTest(name = "status={0} amount={1} score={2} -> {3}")
    @CsvSource({
        "Verified, 0.01, 700, true",
        "Suspended, 100.00, 700, true",
        "Suspended, 100.01, 700, false",
        "Verified, 500.00, 599, true",
        "Verified, 500.01, 599, false",
        "Verified, 500.01, 600, true"
    })
    void conditionLimits(String status, double amount, int score, boolean expected) {
        assertEquals(expected, validate(amount, status, score));
    }
}
