package ch.admin.bit.jeap.reaction.observer.reporter.http;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;

/**
 * A token endpoint and the ingestion API of a Reaction Observer Service, on a free local port.
 */
final class StubServer implements AutoCloseable {

    record Request(String method, String path, Map<String, List<String>> headers, String body) {

        String header(String name) {
            return headers.entrySet().stream()
                    .filter(header -> header.getKey().equalsIgnoreCase(name))
                    .map(header -> header.getValue().getFirst())
                    .findFirst().orElse(null);
        }
    }

    record Reply(int status, Map<String, String> headers, String body) {

        static Reply status(int status) {
            return new Reply(status, Map.of(), null);
        }
    }

    static final String TOKEN_PATH = "/token";
    static final String CONTEXT_PATH = "/reaction-observer-service";
    static final String REPORTS_PATH = CONTEXT_PATH + "/ingestion-api/reaction-reports/";

    private final HttpServer server;
    final List<Request> tokenRequests = new CopyOnWriteArrayList<>();
    final List<Request> reportRequests = new CopyOnWriteArrayList<>();
    final List<Request> otherRequests = new CopyOnWriteArrayList<>();
    volatile Function<Request, Reply> reports = request -> Reply.status(204);

    StubServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext(TOKEN_PATH, exchange -> {
            tokenRequests.add(request(exchange));
            reply(exchange, new Reply(200, Map.of("Content-Type", "application/json"),
                    "{\"access_token\":\"token-" + tokenRequests.size() + "\",\"token_type\":\"Bearer\",\"expires_in\":300}"));
        });
        server.createContext(REPORTS_PATH, exchange -> {
            Request request = request(exchange);
            reportRequests.add(request);
            reply(exchange, reports.apply(request));
        });
        server.createContext("/", exchange -> {
            otherRequests.add(request(exchange));
            reply(exchange, Reply.status(200));
        });
        server.start();
    }

    String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    void handleReport(UUID reportId, HttpHandler handler) {
        server.createContext(REPORTS_PATH + reportId, handler);
    }

    @Override
    public void close() {
        server.stop(0);
    }

    private static Request request(HttpExchange exchange) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        return new Request(exchange.getRequestMethod(), exchange.getRequestURI().getPath(),
                Map.copyOf(exchange.getRequestHeaders()), body);
    }

    private static void reply(HttpExchange exchange, Reply reply) throws IOException {
        reply.headers().forEach((name, value) -> exchange.getResponseHeaders().add(name, value));
        byte[] body = reply.body() == null ? new byte[0] : reply.body().getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(reply.status(), body.length == 0 ? -1 : body.length);
        if (body.length > 0) {
            exchange.getResponseBody().write(body);
        }
        exchange.close();
    }
}
