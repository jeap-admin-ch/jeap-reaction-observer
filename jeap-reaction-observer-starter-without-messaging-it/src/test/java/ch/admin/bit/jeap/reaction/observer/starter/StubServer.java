package ch.admin.bit.jeap.reaction.observer.starter;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * A token endpoint, the ingestion API of a Reaction Observer Service and another service, on a free local port.
 */
final class StubServer implements AutoCloseable {

    static final String TOKEN_PATH = "/token";
    static final String CONTEXT_PATH = "/reaction-observer-service";
    static final String REPORTS_PATH = CONTEXT_PATH + "/ingestion-api/reaction-reports/";

    private final HttpServer server;
    final List<String> reports = new CopyOnWriteArrayList<>();
    final List<String> productRequests = new CopyOnWriteArrayList<>();

    StubServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext(TOKEN_PATH, exchange -> {
            exchange.getRequestBody().readAllBytes();
            reply(exchange, 200, "{\"access_token\":\"token\",\"token_type\":\"Bearer\",\"expires_in\":300}");
        });
        server.createContext(REPORTS_PATH, exchange -> {
            reports.add(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            reply(exchange, 204, null);
        });
        server.createContext("/api/products/", exchange -> {
            productRequests.add(exchange.getRequestURI().getPath());
            reply(exchange, 200, "{}");
        });
        server.start();
    }

    String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @Override
    public void close() {
        server.stop(0);
    }

    private static void reply(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body == null ? new byte[0] : body.getBytes(StandardCharsets.UTF_8);
        if (bytes.length > 0) {
            exchange.getResponseHeaders().add("Content-Type", "application/json");
        }
        exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
        if (bytes.length > 0) {
            exchange.getResponseBody().write(bytes);
        }
        exchange.close();
    }
}
