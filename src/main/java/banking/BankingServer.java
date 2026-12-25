package banking;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Small web server that connects the three HTML pages to the controllers.
 * Requests are handled one at a time, so the controllers need no locking.
 */
public class BankingServer {
    private static final List<String> TRIGGERS = List.of("Verify", "Violation", "AdminAction", "Appeal");

    private final AccountService accountService = new AccountService();
    private final ClientController clientController = new ClientController(accountService);
    private final AdminController adminController = new AdminController(accountService);
    private final LoginController loginController = new LoginController();

    private final Map<String, String> clientSessions = new HashMap<>(); // token -> account number
    private final Map<String, String> adminSessions = new HashMap<>();  // token -> admin ID

    private final HttpServer server;

    BankingServer(int port) throws IOException {
        addDemoData();
        server = HttpServer.create(new InetSocketAddress("localhost", port), 0);
        server.createContext("/", this::handle);
    }

    public static void main(String[] args) throws IOException {
        BankingServer app = new BankingServer(8080);
        app.start();
        System.out.println("Banking system is running: http://localhost:" + app.getPort() + "/login.html");
        System.out.println("Stop it with Ctrl+C");
        // exec:java ends the program when main returns, so keep it alive
        try {
            Thread.currentThread().join();
        } catch (InterruptedException e) {
            app.stop();
        }
    }

    void start() {
        server.start();
    }

    void stop() {
        server.stop(0);
    }

    int getPort() {
        return server.getAddress().getPort();
    }

    private void addDemoData() {
        accountService.addAccount(new Account("ACC-1001", "John Doe", 1000.0, "Verified", 720));
        accountService.addAccount(new Account("ACC-1002", "Sara Adel", 2000.0, "Verified", 550));
        accountService.addAccount(new Account("ACC-1003", "Omar Khaled", 500.0, "Suspended", 680));
        accountService.addAccount(new Account("ACC-1004", "Mona Samy", 300.0, "Closed", 640));
        accountService.register("ACC-1005", "Ali Hassan", 700);
        for (Account account : accountService.getAccounts()) {
            loginController.addUser(account.getAccountNumber(), "1234", "Client");
        }
        loginController.addUser("ACC-0001", "admin123", "Administrator");
    }

    private void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            String path = exchange.getRequestURI().getPath();
            if (path.startsWith("/api/")) {
                handleApi(exchange, path);
            } else {
                sendPage(exchange, path.equals("/") ? "/login.html" : path);
            }
        }
    }

    private void handleApi(HttpExchange exchange, String path) throws IOException {
        Map<String, String> form = readForm(exchange);
        String token = exchange.getRequestHeaders().getFirst("X-Session");
        String client = clientSessions.get(token);
        boolean admin = adminSessions.containsKey(token);

        // Every action that changes data must be a POST
        boolean post = exchange.getRequestMethod().equals("POST");

        if (path.equals("/api/login") && post) {
            login(exchange, form);
        } else if (path.equals("/api/logout") && post) {
            clientSessions.remove(token);
            adminSessions.remove(token);
            send(exchange, 200, "{}");
        } else if (path.equals("/api/account") && client != null) {
            send(exchange, 200, accountJson(client));
        } else if (path.equals("/api/transaction") && post && client != null) {
            transaction(exchange, form, client);
        } else if (path.equals("/api/admin/accounts") && admin) {
            send(exchange, 200, adminJson());
        } else if (path.equals("/api/admin/transition") && post && admin) {
            String message = adminController.handleTransition(
                    form.getOrDefault("account", ""), form.getOrDefault("trigger", ""));
            send(exchange, message.startsWith("Status updated") ? 200 : 409, messageJson(message));
        } else {
            send(exchange, 401, messageJson("Please log in."));
        }
    }

    private void login(HttpExchange exchange, Map<String, String> form) throws IOException {
        String id = form.get("clientId");
        String role = form.get("role");
        Map<String, String> errors = loginController.login(id, form.get("password"), role);
        if (!errors.isEmpty()) {
            String json = errors.entrySet().stream()
                    .map(e -> quote(e.getKey()) + ":" + quote(e.getValue()))
                    .collect(Collectors.joining(",", "{\"errors\":{", "}}"));
            send(exchange, 400, json);
            return;
        }
        String token = UUID.randomUUID().toString();
        (role.equals("Administrator") ? adminSessions : clientSessions).put(token, id);
        send(exchange, 200, "{\"token\":" + quote(token)
                + ",\"page\":" + quote(LoginController.pageFor(role)) + "}");
    }

    private void transaction(HttpExchange exchange, Map<String, String> form, String client) throws IOException {
        String amountText = form.get("amount");
        String error = InputValidator.checkAmount(amountText);
        if (error != null) {
            send(exchange, 400, messageJson(error));
            return;
        }
        double amount = Double.parseDouble(amountText);
        String message;
        switch (form.getOrDefault("type", "")) {
            case "deposit":
                message = clientController.handleDeposit(client, amount);
                break;
            case "withdraw":
                message = clientController.handleWithdrawal(client, amount);
                break;
            case "transfer":
                message = clientController.handleTransfer(client, form.getOrDefault("target", ""), amount);
                break;
            default:
                message = "Unknown transaction type";
        }
        send(exchange, message.endsWith("successful") ? 200 : 409, messageJson(message));
    }

    private String accountJson(String accountNumber) {
        Account account = accountService.findAccount(accountNumber);
        String statement = clientController.getStatement(accountNumber).stream()
                .map(BankingServer::quote).collect(Collectors.joining(","));
        return "{\"owner\":" + quote(account.getOwnerName())
                + ",\"number\":" + quote(accountNumber)
                + ",\"balance\":" + quote(ClientController.money(account.getBalance()))
                + ",\"status\":" + quote(account.getStatus())
                + ",\"statement\":[" + statement + "]}";
    }

    private String adminJson() {
        String accounts = accountService.getAccounts().stream().map(account -> {
            String allowed = TRIGGERS.stream()
                    .filter(trigger -> adminController.isAllowed(account.getAccountNumber(), trigger))
                    .map(BankingServer::quote).collect(Collectors.joining(","));
            return "{\"number\":" + quote(account.getAccountNumber())
                    + ",\"owner\":" + quote(account.getOwnerName())
                    + ",\"status\":" + quote(account.getStatus())
                    + ",\"allowed\":[" + allowed + "]}";
        }).collect(Collectors.joining(","));
        String log = adminController.getAuditLog().stream()
                .map(BankingServer::quote).collect(Collectors.joining(","));
        return "{\"accounts\":[" + accounts + "],\"log\":[" + log + "]}";
    }

    private void sendPage(HttpExchange exchange, String path) throws IOException {
        // Only plain file names, so nothing outside the web folder can be read
        byte[] body = null;
        if (path.matches("/[a-z]+\\.(html|css|js)")) {
            try (InputStream in = BankingServer.class.getResourceAsStream("/web" + path)) {
                body = in == null ? null : in.readAllBytes();
            }
        }
        if (body == null) {
            send(exchange, 404, messageJson("Page not found"));
            return;
        }
        String type = path.endsWith(".css") ? "text/css"
                : path.endsWith(".js") ? "text/javascript" : "text/html";
        send(exchange, 200, type, body);
    }

    private static Map<String, String> readForm(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        Map<String, String> form = new HashMap<>();
        for (String pair : body.split("&")) {
            int equals = pair.indexOf('=');
            if (equals > 0) {
                form.put(pair.substring(0, equals),
                        URLDecoder.decode(pair.substring(equals + 1), StandardCharsets.UTF_8));
            }
        }
        return form;
    }

    private static String messageJson(String message) {
        return "{\"message\":" + quote(message) + "}";
    }

    private static String quote(String text) {
        return "\"" + text.replace("\\", "\\\\").replace("\"", "\\\"").replaceAll("\\p{Cntrl}", " ") + "\"";
    }

    private static void send(HttpExchange exchange, int code, String json) throws IOException {
        send(exchange, code, "application/json", json.getBytes(StandardCharsets.UTF_8));
    }

    private static void send(HttpExchange exchange, int code, String type, byte[] body) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", type + "; charset=utf-8");
        exchange.sendResponseHeaders(code, body.length);
        exchange.getResponseBody().write(body);
    }
}
