package co.istad.gateway_server.config;

import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import reactor.core.publisher.Mono;

import java.security.Principal;

/**
 * Rate limiter KeyResolver that keys by authenticated principal when present,
 * and falls back to client IP (X-Forwarded-For / remoteAddress) for unauthenticated
 * public endpoints (such as /api/v1/clusters/install-agent.yaml, /oauth2/**, /api/v1/auth/**).
 * Prevents Spring Cloud Gateway's default PrincipalNameKeyResolver from returning 403 Forbidden
 * on unauthenticated requests.
 */
@Configuration
public class RateLimiterKeyResolverConfig {

    @Bean
    @Primary
    public KeyResolver clientIpOrPrincipalKeyResolver() {
        return exchange -> exchange.getPrincipal()
                .map(Principal::getName)
                .filter(name -> name != null && !name.isBlank())
                .switchIfEmpty(Mono.fromSupplier(() -> {
                    String forwarded = exchange.getRequest().getHeaders().getFirst("X-Forwarded-For");
                    if (forwarded != null && !forwarded.isBlank()) {
                        return "ip:" + forwarded.split(",")[0].trim();
                    }
                    if (exchange.getRequest().getRemoteAddress() != null
                            && exchange.getRequest().getRemoteAddress().getAddress() != null) {
                        return "ip:" + exchange.getRequest().getRemoteAddress().getAddress().getHostAddress();
                    }
                    return "ip:anonymous";
                }));
    }
}
