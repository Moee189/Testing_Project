package banking;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Controller class coordinating user actions (GUI requests) with services.
 */
class ClientController {
    static final double DAILY_TRANSFER_LIMIT = 1000.0;

    private final AccountService accountService;
    private final Clock clock;

    // Money already transferred today, per account
    private final Map<String, Double> transferredToday = new HashMap<>();
    private LocalDate transferDay;

    private final Map<String, List<String>> statements = new HashMap<>();

    public ClientController(AccountService accountService) {
        this(accountService, Clock.systemDefaultZone());
    }

    /** The clock is a parameter so that tests can move to the next day. */
    public ClientController(AccountService accountService, Clock clock) {
        this.accountService = accountService;
        this.clock = clock;
        this.transferDay = LocalDate.now(clock);
    }

    public String handleDeposit(String accountNumber, double amount) {
        boolean success = accountService.processDeposit(accountNumber, amount);
        if (success) {
            record(accountNumber, "Deposit", amount);
            return "Deposit successful";
        } else {
            return "Deposit failed: Invalid amount or account closed";
        }
    }

    public String handleWithdrawal(String accountNumber, double amount) {
        Account account = accountService.findAccount(accountNumber);
        if (account != null && account.canWithdraw(amount)) {
            String denied = checkCreditScore(account, amount);
            if (denied != null) {
                return denied;
            }
        }
        boolean success = accountService.processWithdrawal(accountNumber, amount);
        if (success) {
            record(accountNumber, "Withdrawal", amount);
            return "Withdrawal successful";
        } else {
            return "Withdrawal failed: Insufficient funds, suspended/closed account, or invalid amount";
        }
    }

    public String handleTransfer(String sourceAccNo, String targetAccNo, double amount) {
        Account source = accountService.findAccount(sourceAccNo);
        Account target = accountService.findAccount(targetAccNo);

        if (source == null || target == null) {
            return "Transfer failed: Account not found";
        }

        double remaining = remainingTransferLimit(sourceAccNo);
        if (!source.canTransfer(target, amount, remaining)) {
            return "Transfer failed: Check status, balance, or transfer limit ("
                    + money(DAILY_TRANSFER_LIMIT) + ")";
        }
        String denied = checkCreditScore(source, amount);
        if (denied != null) {
            return denied;
        }

        source.transfer(target, amount, remaining);
        transferredToday.merge(sourceAccNo, amount, Double::sum);
        record(sourceAccNo, "Transfer to " + targetAccNo, amount);
        record(targetAccNo, "Transfer from " + sourceAccNo, amount);
        return "Transfer successful";
    }

    /** Checks whether the client may take a loan. It does not pay the loan out. */
    public String handleLoanRequest(String accountNumber, double amount) {
        Account account = accountService.findAccount(accountNumber);
        if (account == null || !account.getStatus().equals("Verified") || !(amount > 0)) {
            return "Loan failed: Invalid amount or account not verified";
        }
        String denied = checkCreditScore(account, amount);
        return denied != null ? denied : "Loan request approved";
    }

    public double remainingTransferLimit(String accountNumber) {
        LocalDate today = LocalDate.now(clock);
        if (!today.equals(transferDay)) {
            transferredToday.clear();
            transferDay = today;
        }
        double remaining = DAILY_TRANSFER_LIMIT - transferredToday.getOrDefault(accountNumber, 0.0);
        return Math.round(remaining * 100) / 100.0;
    }

    public List<String> getStatement(String accountNumber) {
        return statements.getOrDefault(accountNumber, List.of());
    }

    /** Returns null if the score is good enough, otherwise the message for the client. */
    private String checkCreditScore(Account account, double amount) {
        try {
            boolean approved = CreditScoreService.isApproved(
                    account.getCreditScore(), amount, account.getStatus());
            return approved ? null : CreditScoreService.DENIED_MESSAGE;
        } catch (IllegalArgumentException e) {
            return e.getMessage();
        }
    }

    private void record(String accountNumber, String description, double amount) {
        statements.computeIfAbsent(accountNumber, key -> new ArrayList<>())
                .add(description + ": " + money(amount));
    }

    static String money(double amount) {
        return String.format(Locale.US, "$%,.2f", amount);
    }
}
