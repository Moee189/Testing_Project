package banking;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Duration;
import org.junit.jupiter.api.*;
import org.openqa.selenium.By;
import org.openqa.selenium.JavascriptExecutor;
import org.openqa.selenium.WebDriver;
import org.openqa.selenium.WebElement;
import org.openqa.selenium.WindowType;
import org.openqa.selenium.chrome.ChromeDriver;
import org.openqa.selenium.chrome.ChromeOptions;
import org.openqa.selenium.support.ui.ExpectedConditions;
import org.openqa.selenium.support.ui.WebDriverWait;

/** Selenium tests of the three pages. Run with: mvn test -Pgui (needs Google Chrome). */
@Tag("gui")
class GuiTest {
    private static WebDriver driver;
    private static WebDriverWait wait;
    private BankingServer server;

    @BeforeAll
    static void openBrowser() {
        ChromeOptions options = new ChromeOptions();
        options.addArguments("--headless=new", "--window-size=1200,1000");
        if (System.getenv("CHROME_NO_SANDBOX") != null) { // only needed when running as root in a container
            options.addArguments("--no-sandbox");
        }
        driver = new ChromeDriver(options);
        wait = new WebDriverWait(driver, Duration.ofSeconds(5));
    }

    @AfterAll
    static void closeBrowser() {
        if (driver != null) {
            driver.quit();
        }
    }

    @BeforeEach
    void startServer() throws Exception {
        server = new BankingServer(0);
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop();
    }

    // Helpers

    private WebElement el(String id) {
        return driver.findElement(By.id(id));
    }

    private void waitForText(String id, String text) {
        wait.until(ExpectedConditions.textToBe(By.id(id), text));
    }

    private void openLogin() {
        driver.get("http://localhost:" + server.getPort() + "/login.html");
    }

    private void login(String id, String password, String roleId) {
        openLogin();
        el("clientId").sendKeys(id);
        el("password").sendKeys(password);
        el(roleId).click();
        el("loginButton").click();
    }

    private void loginClient(String id) {
        login(id, "1234", "roleClient");
        waitForText("number", id);
    }

    private void loginAdmin() {
        login("ACC-0001", "admin123", "roleAdmin");
        wait.until(ExpectedConditions.presenceOfElementLocated(By.id("ACC-1001")));
    }

    private WebElement adminButton(String account, String trigger) {
        return driver.findElement(By.cssSelector("#" + account + " button[data-trigger=" + trigger + "]"));
    }

    private void waitForStatus(String account, String status) {
        wait.until(ExpectedConditions.textToBe(By.cssSelector("#" + account + " .status"), status));
    }

    private void assertButtons(boolean deposit, boolean withdraw, boolean transfer) {
        assertEquals(deposit, el("depositButton").isEnabled());
        assertEquals(withdraw, el("withdrawButton").isEnabled());
        assertEquals(transfer, el("transferButton").isEnabled());
    }

    // Page 1: login

    @Test
    void emptyLoginShowsAllErrors() {
        openLogin();
        el("loginButton").click();
        waitForText("clientIdError", "Client ID cannot be blank.");
        assertEquals("Password must be at least 4 characters long.", el("passwordError").getText());
        assertEquals("Please select a user role.", el("roleError").getText());
        assertTrue(driver.getCurrentUrl().endsWith("login.html"));
    }

    @Test
    void wrongFormatsShowErrors() {
        login("1001", "123456789", "roleClient");
        waitForText("clientIdError", "Invalid format. Expected format: ACC-XXXX.");
        assertEquals("Password cannot exceed 8 characters.", el("passwordError").getText());
    }

    @Test
    void wrongRoleIsRejected() {
        login("ACC-1001", "1234", "roleAdmin");
        waitForText("formError", "Wrong ID, password or role.");
    }

    @Test
    void eachRoleOpensItsDashboard() {
        login("ACC-1001", "1234", "roleClient");
        wait.until(ExpectedConditions.urlContains("dashboard.html"));
        login("ACC-0001", "admin123", "roleAdmin");
        wait.until(ExpectedConditions.urlContains("admin.html"));
    }

    // Page 2: client dashboard

    @Test
    void verifiedClientCanDepositWithdrawAndTransfer() {
        loginClient("ACC-1001");
        assertEquals("John Doe", el("owner").getText());
        assertEquals("rgba(23, 128, 61, 1)", el("status").getCssValue("background-color")); // green
        assertButtons(true, true, true);

        el("amount").sendKeys("200");
        el("depositButton").click();
        waitForText("notice", "Deposit successful");
        waitForText("balance", "$1,200.00");

        el("amount").sendKeys("100");
        el("withdrawButton").click();
        waitForText("notice", "Withdrawal successful");
        waitForText("balance", "$1,100.00");

        el("amount").sendKeys("50");
        el("target").sendKeys("ACC-1002");
        el("transferButton").click();
        waitForText("notice", "Transfer successful");
        waitForText("balance", "$1,050.00");
    }

    @Test
    void invalidAmountsShowInlineErrors() {
        loginClient("ACC-1001");
        String[][] cases = {
            {"-5", "Amount must be greater than zero."},
            {"0", "Amount must be greater than zero."},
            {"abc", "Amount must be a number."},
            {"", "Amount is required."}
        };
        for (String[] c : cases) {
            el("amount").clear();
            el("amount").sendKeys(c[0]);
            el("depositButton").click();
            assertEquals(c[1], el("amountError").getText());
        }
        assertEquals("", el("notice").getText());
        assertEquals("$1,000.00", el("balance").getText());
    }

    @Test
    void lowCreditScoreBlocksHighValueTransfer() {
        loginClient("ACC-1002");
        el("amount").sendKeys("500.01");
        el("target").sendKeys("ACC-1001");
        el("transferButton").click();
        waitForText("notice", "Transaction denied: Credit score below 600 threshold for high-value requests.");
        assertEquals("$2,000.00", el("balance").getText());
    }

    @Test
    void suspendedClientCanOnlyDeposit() {
        loginClient("ACC-1003");
        assertEquals("rgba(192, 86, 0, 1)", el("status").getCssValue("background-color")); // orange
        assertButtons(true, false, false);
    }

    @Test
    void closedAndUnverifiedClientsHaveNoTransactions() {
        loginClient("ACC-1004");
        assertEquals("rgba(185, 28, 28, 1)", el("status").getCssValue("background-color")); // red
        assertButtons(false, false, false);
        loginClient("ACC-1005");
        assertButtons(false, false, false);
    }

    @Test
    void enablingADisabledButtonByScriptStillFails() {
        loginClient("ACC-1003");
        el("amount").sendKeys("10");
        ((JavascriptExecutor) driver).executeScript(
                "const b = document.getElementById('withdrawButton'); b.disabled = false; b.click();");
        waitForText("notice", "Withdrawal failed: Insufficient funds, suspended/closed account, or invalid amount");
        assertEquals("$500.00", el("balance").getText());
    }

    // Page 3: admin

    @Test
    void adminButtonsFollowTheStateDiagram() {
        loginAdmin();
        String[][] allowed = {
            {"ACC-1005", "Verify Violation AdminAction"}, // Unverified
            {"ACC-1001", "Violation AdminAction"},        // Verified
            {"ACC-1003", "AdminAction Appeal"},           // Suspended
            {"ACC-1004", "Appeal"}                        // Closed
        };
        for (String[] row : allowed) {
            for (String trigger : new String[] {"Verify", "Violation", "AdminAction", "Appeal"}) {
                assertEquals(row[1].contains(trigger), adminButton(row[0], trigger).isEnabled(),
                        row[0] + " " + trigger);
            }
        }
    }

    @Test
    void adminActionUpdatesTableAndAuditLog() {
        loginAdmin();
        adminButton("ACC-1005", "Verify").click();
        waitForStatus("ACC-1005", "Verified");
        waitForText("log", "ACC-1005: Verify (Unverified -> Verified)");
        adminButton("ACC-1004", "Appeal").click();
        waitForStatus("ACC-1004", "Suspended");
    }

    @Test
    void suspendLocksAnOpenClientDashboard() {
        loginClient("ACC-1001");
        String clientTab = driver.getWindowHandle();
        driver.switchTo().newWindow(WindowType.TAB);
        try {
            loginAdmin();
            adminButton("ACC-1001", "Violation").click();
            waitForStatus("ACC-1001", "Suspended");
        } finally {
            driver.close();
            driver.switchTo().window(clientTab);
        }
        waitForText("status", "Suspended"); // without reloading the page
        assertButtons(true, false, false);
    }
}
