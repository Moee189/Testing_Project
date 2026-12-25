package banking;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.*;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

/** System tests over HTTP: the same requests that the pages send, without a browser. */
class ServerTest {
    private final HttpClient http = HttpClient.newHttpClient();
    private BankingServer server;

    @BeforeEach
    void start() throws Exception {
        server = new BankingServer(0); // 0 = any free port
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop();
    }

    private HttpResponse<String> send(String path, String token, String form) throws Exception {
        HttpRequest.Builder request = HttpRequest.newBuilder(
                URI.create("http://localhost:" + server.getPort() + path)).header("X-Session", token);
        if (form != null) {
            request.POST(HttpRequest.BodyPublishers.ofString(form));
        }
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private String login(String id, String password, String role) throws Exception {
        String body = send("/api/login", "", "clientId=" + id + "&password=" + password + "&role=" + role).body();
        return body.replaceAll(".*\"token\":\"([^\"]+)\".*", "$1");
    }

    @ParameterizedTest
    @ValueSource(strings = {"/", "/login.html", "/dashboard.html", "/admin.html", "/style.css", "/common.js"})
    void pagesAreServed(String path) throws Exception {
        assertEquals(200, send(path, "", null).statusCode());
    }

    @ParameterizedTest
    @ValueSource(strings = {"/missing.html", "/../pom.xml", "/%2e%2e/banking/Account.class"})
    void otherFilesAreNotServed(String path) throws Exception {
        assertEquals(404, send(path, "", null).statusCode());
    }

    @Test
    void emptyLoginReturnsAllErrors() throws Exception {
        HttpResponse<String> response = send("/api/login", "", "clientId=&password=&role=");
        assertEquals(400, response.statusCode());
        assertTrue(response.body().contains("Client ID cannot be blank."));
        assertTrue(response.body().contains("Password must be at least 4 characters long."));
        assertTrue(response.body().contains("Please select a user role."));
    }

    @Test
    void requestsWithoutLoginAreRejected() throws Exception {
        assertEquals(401, send("/api/account", "", null).statusCode());
        assertEquals(401, send("/api/admin/accounts", "", null).statusCode());
        assertEquals(401, send("/api/transaction", "wrong", "type=deposit&amount=5").statusCode());
    }

    @Test
    void clientCannotUseAdminActions() throws Exception {
        String token = login("ACC-1003", "1234", "Client");
        assertEquals(401, send("/api/admin/transition", token, "account=ACC-1003&trigger=Appeal").statusCode());
        assertTrue(send("/api/account", token, null).body().contains("\"status\":\"Suspended\""));
    }

    @Test
    void transactionsUpdateTheBalance() throws Exception {
        String token = login("ACC-1001", "1234", "Client");
        assertEquals(200, send("/api/transaction", token, "type=deposit&amount=250.50").statusCode());
        assertEquals(200, send("/api/transaction", token, "type=withdraw&amount=50.50").statusCode());
        assertEquals(200, send("/api/transaction", token, "type=transfer&amount=200&target=ACC-1002").statusCode());
        String account = send("/api/account", token, null).body();
        assertTrue(account.contains("\"balance\":\"$1,000.00\""));
        assertTrue(account.contains("Transfer to ACC-1002: $200.00"));
    }

    @Test
    void invalidTransactionsAreRejectedByTheServer() throws Exception {
        String token = login("ACC-1001", "1234", "Client");
        assertEquals(400, send("/api/transaction", token, "type=deposit&amount=NaN").statusCode());
        assertEquals(400, send("/api/transaction", token, "type=deposit&amount=-5").statusCode());
        assertEquals(409, send("/api/transaction", token, "type=gift&amount=5").statusCode());
        assertEquals(409, send("/api/transaction", token, "type=withdraw&amount=5000").statusCode());
    }

    @Test
    void adminChangesStatusAndClientIsLocked() throws Exception {
        String admin = login("ACC-0001", "admin123", "Administrator");
        String client = login("ACC-1001", "1234", "Client");
        assertEquals(200, send("/api/admin/transition", admin, "account=ACC-1001&trigger=Violation").statusCode());
        assertEquals(409, send("/api/transaction", client, "type=withdraw&amount=10").statusCode());
        assertEquals(409, send("/api/admin/transition", admin, "account=ACC-1001&trigger=Verify").statusCode());
        assertTrue(send("/api/admin/accounts", admin, null).body()
                .contains("ACC-1001: Verify blocked (account is Suspended)"));
    }

    @Test
    void logoutEndsTheSession() throws Exception {
        String token = login("ACC-1001", "1234", "Client");
        assertEquals(200, send("/api/logout", token, "").statusCode());
        assertEquals(401, send("/api/account", token, null).statusCode());
    }
}
