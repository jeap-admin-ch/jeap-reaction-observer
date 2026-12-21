package ch.admin.bit.jeap.reaction.observer.reporter.http;

import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/**
 * Sends the reports with a client of the JDK of its own: not with a {@code RestClient} of Spring Boot, so that the
 * observation of the outgoing HTTP requests never sees them, and the reports create no reactions of their own. The
 * client follows no redirect, and repeats no request.
 */
final class JdkHttpReportSender implements ReportSender {

    private final HttpClient httpClient;
    private final URI reportsUri;

    /**
     * @param reportsUri the collection of the reports in the ingestion API, without a trailing slash
     */
    JdkHttpReportSender(HttpClient httpClient, URI reportsUri) {
        this.httpClient = httpClient;
        this.reportsUri = reportsUri;
    }

    static HttpClient httpClient(Duration connectTimeout) {
        return HttpClient.newBuilder()
                .connectTimeout(connectTimeout)
                .followRedirects(HttpClient.Redirect.NEVER)
                .build();
    }

    @Override
    public Response send(ReactionReport report, String accessToken, Duration timeout) throws IOException, InterruptedException {
        HttpRequest request = HttpRequest.newBuilder(URI.create(reportsUri + "/" + report.reportId()))
                .timeout(timeout)
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + accessToken)
                .PUT(HttpRequest.BodyPublishers.ofByteArray(report.body()))
                .build();
        // The JDK request timeout ends at the headers. Do not wait for an error body that may never finish.
        HttpResponse<InputStream> response = httpClient.send(request, HttpResponse.BodyHandlers.ofInputStream());
        try (InputStream ignored = response.body()) {
            return new Response(response.statusCode(), response.headers().firstValue("Retry-After"));
        }
    }

    /** At once: the last attempt is over, or was interrupted at the end of the shutdown timeout. */
    @Override
    public void close() {
        httpClient.shutdownNow();
    }
}
