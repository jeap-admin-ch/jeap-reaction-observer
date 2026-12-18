package ch.admin.bit.jeap.reaction.observer.starter;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;

/**
 * A service without jEAP Messaging that uses the starter: it answers a request for a price by calling another
 * service with a {@link RestClient}. Like every service with an OAuth2 client, it has a security configuration of its
 * own; this one allows every request.
 */
@SpringBootApplication
public class ServiceWithoutMessaging {

    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
    SecurityFilterChain securityFilterChain(HttpSecurity http) {
        return http.authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
                .csrf(csrf -> csrf.disable())
                .build();
    }

    @RestController
    static class PriceController {

        private final RestClient products;

        PriceController(RestClient.Builder restClientBuilder, @Value("${products.url}") String productsUrl) {
            this.products = restClientBuilder.baseUrl(productsUrl).build();
        }

        @GetMapping("/api/prices/{productId}")
        String price(@PathVariable String productId) {
            products.get().uri("/api/products/{productId}", productId).retrieve().toBodilessEntity();
            return "42";
        }
    }
}
