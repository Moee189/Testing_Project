package banking;

/**
 * Client Credit Score Check for high-value withdrawals, transfers and loan requests.
 */
class CreditScoreService {
    static final int MIN_SCORE = 300;
    static final int MAX_SCORE = 850;
    static final int REQUIRED_SCORE = 600;
    static final double HIGH_VALUE_AMOUNT = 500.0;

    static final String DENIED_MESSAGE =
            "Transaction denied: Credit score below 600 threshold for high-value requests.";
    static final String INVALID_SCORE_MESSAGE =
            "Invalid credit score. Score must be between 300 and 850.";

    static boolean isHighValue(double amount) {
        return amount > HIGH_VALUE_AMOUNT;
    }

    static boolean isApproved(int creditScore, double amount, String accountStatus) {
        // The account state is checked first, regardless of the score
        if (!accountStatus.equals("Verified")) {
            return false;
        }
        if (creditScore < MIN_SCORE || creditScore > MAX_SCORE) {
            throw new IllegalArgumentException(INVALID_SCORE_MESSAGE);
        }
        return !isHighValue(amount) || creditScore >= REQUIRED_SCORE;
    }
}
