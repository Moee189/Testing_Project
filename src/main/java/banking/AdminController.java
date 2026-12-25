package banking;

import java.util.ArrayList;
import java.util.List;

/**
 * Handles the admin page: state transitions and the audit log.
 */
class AdminController {
    private final AccountService accountService;
    private final List<String> auditLog = new ArrayList<>();

    public AdminController(AccountService accountService) {
        this.accountService = accountService;
    }

    public boolean isAllowed(String accountNumber, String trigger) {
        Account account = accountService.findAccount(accountNumber);
        return account != null && account.nextStatus(trigger) != null;
    }

    public String handleTransition(String accountNumber, String trigger) {
        Account account = accountService.findAccount(accountNumber);
        if (account == null) {
            return "Action failed: Account not found";
        }
        String before = account.getStatus();
        if (!account.updateStatus(trigger)) {
            auditLog.add(accountNumber + ": " + trigger + " blocked (account is " + before + ")");
            return "Action blocked: " + trigger + " is not allowed for a " + before + " account";
        }
        auditLog.add(accountNumber + ": " + trigger + " (" + before + " -> " + account.getStatus() + ")");
        return "Status updated: " + accountNumber + " is now " + account.getStatus();
    }

    public List<String> getAuditLog() {
        return auditLog;
    }
}
