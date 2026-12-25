package banking;

import java.util.ArrayList;
import java.util.List;

/**
 * Service layer handling account business rules and validations.
 */
class AccountService {
    private final List<Account> accounts = new ArrayList<>();

    public void addAccount(Account account) {
        accounts.add(account);
    }

    /** The [Initial] -> Unverified step of the state diagram. Returns null if the data is not valid. */
    public Account register(String accountNumber, String ownerName, int creditScore) {
        if (InputValidator.checkClientId(accountNumber) != null || ownerName.isBlank()
                || findAccount(accountNumber) != null) {
            return null;
        }
        Account account = new Account(accountNumber, ownerName, 0.0, "Unverified", creditScore);
        addAccount(account);
        return account;
    }

    public Account findAccount(String accountNumber) {
        for (Account acc : accounts) {
            if (acc.getAccountNumber().equals(accountNumber)) {
                return acc;
            }
        }
        return null;
    }

    public List<Account> getAccounts() {
        return accounts;
    }

    public boolean processDeposit(String accountNumber, double amount) {
        Account acc = findAccount(accountNumber);
        if (acc == null) return false;
        return acc.deposit(amount);
    }

    public boolean processWithdrawal(String accountNumber, double amount) {
        Account acc = findAccount(accountNumber);
        if (acc == null) return false;
        return acc.withdraw(amount);
    }
}
