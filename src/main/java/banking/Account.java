package banking;

/**
 * Represents a bank account with balance, status, and transaction capabilities.
 */
class Account {
    private final String accountNumber;
    private final String ownerName;
    private final int creditScore;
    private double balance;
    private String status; // "Unverified", "Verified", "Suspended", "Closed"

    public Account(String accountNumber, double initialBalance, String initialStatus) {
        this(accountNumber, "", initialBalance, initialStatus, 700);
    }

    public Account(String accountNumber, String ownerName, double initialBalance,
                   String initialStatus, int creditScore) {
        this.accountNumber = accountNumber;
        this.ownerName = ownerName;
        this.balance = initialBalance;
        this.status = initialStatus;
        this.creditScore = creditScore;
    }

    public boolean canDeposit(double amount) {
        if (status.equals("Closed") || status.equals("Unverified")) {
            return false;
        }
        return isValidAmount(amount);
    }

    public boolean canWithdraw(double amount) {
        return status.equals("Verified") && isValidAmount(amount) && amount <= balance;
    }

    public boolean canTransfer(Account targetAccount, double amount, double transferLimit) {
        if (!canWithdraw(amount) || amount > transferLimit) {
            return false;
        }
        // The target must be able to receive the money, otherwise it would be lost
        return targetAccount != null && targetAccount != this && targetAccount.canDeposit(amount);
    }

    public boolean deposit(double amount) {
        if (!canDeposit(amount)) {
            return false;
        }
        balance = roundToCents(balance + amount);
        return true;
    }

    public boolean withdraw(double amount) {
        if (!canWithdraw(amount)) {
            return false;
        }
        balance = roundToCents(balance - amount);
        return true;
    }

    public boolean transfer(Account targetAccount, double amount, double transferLimit) {
        if (!canTransfer(targetAccount, amount, transferLimit)) {
            return false;
        }
        withdraw(amount);
        targetAccount.deposit(amount);
        return true;
    }

    /**
     * Applies a state diagram trigger. Returns false and changes nothing if the
     * transition is not in the diagram.
     */
    public boolean updateStatus(String trigger) {
        String next = nextStatus(trigger);
        if (next == null) {
            return false;
        }
        status = next;
        return true;
    }

    /** The state that the trigger leads to, or null if the transition is illegal. */
    public String nextStatus(String trigger) {
        switch (trigger) {
            case "Verify":
                return status.equals("Unverified") ? "Verified" : null;
            case "Violation":
                return status.equals("Unverified") || status.equals("Verified") ? "Suspended" : null;
            case "AdminAction":
                return status.equals("Closed") ? null : "Closed";
            case "Appeal":
                if (status.equals("Suspended")) return "Verified";
                if (status.equals("Closed")) return "Suspended";
                return null;
            default:
                return null;
        }
    }

    private static boolean isValidAmount(double amount) {
        return amount > 0 && Double.isFinite(amount);
    }

    private static double roundToCents(double value) {
        return Math.round(value * 100) / 100.0;
    }

    public double getBalance() {
        return balance;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public String getAccountNumber() {
        return accountNumber;
    }

    public String getOwnerName() {
        return ownerName;
    }

    public int getCreditScore() {
        return creditScore;
    }
}
