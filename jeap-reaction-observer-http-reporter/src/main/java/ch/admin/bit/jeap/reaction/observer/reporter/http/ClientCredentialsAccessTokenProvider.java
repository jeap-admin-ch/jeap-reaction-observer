package ch.admin.bit.jeap.reaction.observer.reporter.http;

import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.http.converter.FormHttpMessageConverter;
import org.springframework.security.oauth2.client.AuthorizedClientServiceOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.InMemoryOAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.OAuth2AuthorizeRequest;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientProviderBuilder;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.endpoint.RestClientClientCredentialsTokenResponseClient;
import org.springframework.security.oauth2.client.http.OAuth2ErrorResponseErrorHandler;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.http.converter.OAuth2AccessTokenResponseHttpMessageConverter;
import org.springframework.web.client.RestClient;

import java.net.http.HttpClient;
import java.time.Duration;

/**
 * Fetches the access token of the reports by OAuth2 client credentials and caches it until it expires. It has its
 * own cache and its own client for the token endpoint, built without the customizers of Spring Boot: the observation
 * of the outgoing HTTP requests does not see the token requests either, so the token endpoint does not appear as an
 * action of the service.
 */
final class ClientCredentialsAccessTokenProvider implements AccessTokenProvider {

    private final ClientRegistration clientRegistration;
    private final OAuth2AuthorizedClientService authorizedClients;
    private final AuthorizedClientServiceOAuth2AuthorizedClientManager authorizedClientManager;
    private final HttpClient httpClient;

    /**
     * @param connectTimeout how long establishing the connection to the token endpoint may take
     * @param readTimeout    how long waiting for the response of the token endpoint may take
     */
    ClientCredentialsAccessTokenProvider(ClientRegistration clientRegistration, Duration connectTimeout, Duration readTimeout) {
        this.clientRegistration = clientRegistration;
        InMemoryClientRegistrationRepository clientRegistrations = new InMemoryClientRegistrationRepository(clientRegistration);
        this.authorizedClients = new InMemoryOAuth2AuthorizedClientService(clientRegistrations);
        RestClientClientCredentialsTokenResponseClient tokenResponseClient = new RestClientClientCredentialsTokenResponseClient();
        this.httpClient = JdkHttpReportSender.httpClient(connectTimeout);
        tokenResponseClient.setRestClient(tokenRestClient(httpClient, readTimeout));
        this.authorizedClientManager = new AuthorizedClientServiceOAuth2AuthorizedClientManager(clientRegistrations, authorizedClients);
        this.authorizedClientManager.setAuthorizedClientProvider(OAuth2AuthorizedClientProviderBuilder.builder()
                .clientCredentials(clientCredentials -> clientCredentials.accessTokenResponseClient(tokenResponseClient))
                .build());
    }

    /**
     * Configured like the default client of {@link RestClientClientCredentialsTokenResponseClient}, plus timeouts,
     * and without redirects.
     */
    private static RestClient tokenRestClient(HttpClient httpClient, Duration readTimeout) {
        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(readTimeout);
        return RestClient.builder()
                .requestFactory(requestFactory)
                .messageConverters(converters -> {
                    converters.clear();
                    converters.add(new FormHttpMessageConverter());
                    converters.add(new OAuth2AccessTokenResponseHttpMessageConverter());
                })
                .defaultStatusHandler(new OAuth2ErrorResponseErrorHandler())
                .build();
    }

    @Override
    public String accessToken() {
        OAuth2AuthorizedClient authorizedClient = authorizedClientManager.authorize(OAuth2AuthorizeRequest
                .withClientRegistrationId(clientRegistration.getRegistrationId())
                .principal(principalName())
                .build());
        if (authorizedClient == null) {
            throw new IllegalStateException("No access token for the client registration " +
                                            clientRegistration.getRegistrationId());
        }
        return authorizedClient.getAccessToken().getTokenValue();
    }

    @Override
    public void invalidate() {
        authorizedClients.removeAuthorizedClient(clientRegistration.getRegistrationId(), principalName());
    }

    @Override
    public void close() {
        httpClient.shutdownNow();
    }

    private String principalName() {
        return clientRegistration.getClientId();
    }
}
