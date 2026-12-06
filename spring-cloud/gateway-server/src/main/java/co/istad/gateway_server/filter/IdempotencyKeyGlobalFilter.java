package co.istad.gateway_server.filter;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

/**
 * Global Idempotency-Key guard for mutating API requests (POST / PATCH).
 * When a client sends an "Idempotency-Key" header, duplicate requests with the same
 * key + method + path within 5 minutes are rejected with 409 Conflict to prevent
 * accidental double-billing or duplicate resource creation.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class IdempotencyKeyGlobalFilter implements GlobalFilter, Ordered {

    private static final String HEADER_IDEMPOTENCY_KEY = "Idempotency-Key";
    private static final Duration KEY_TTL = Duration.ofMinutes(5);

    private final ReactiveStringRedisTemplate redisTemplate;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        HttpMethod method = exchange.getRequest().getMethod();
        if (method != HttpMethod.POST && method != HttpMethod.PATCH) {
            return chain.filter(exchange);
        }

        String idempotencyKey = exchange.getRequest().getHeaders().getFirst(HEADER_IDEMPOTENCY_KEY);
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            return chain.filter(exchange);
        }

        String path = exchange.getRequest().getURI().getPath();
        String redisKey = "a8s:idempotency:" + method.name() + ":" + path + ":" + idempotencyKey.trim();

        return redisTemplate.opsForValue()
                .setIfAbsent(redisKey, "1", KEY_TTL)
                .onErrorResume(ex -> {
                    log.warn("Redis idempotency check unavailable ({}); allowing request through.", ex.getMessage());
                    return Mono.just(Boolean.TRUE);
                })
                .flatMap(acquired -> {
                    if (Boolean.TRUE.equals(acquired)) {
                        return chain.filter(exchange);
                    }
                    exchange.getResponse().setStatusCode(HttpStatus.CONFLICT);
                    exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_JSON);
                    exchange.getResponse().getHeaders().add("Idempotency-Replay", "true");
                    byte[] body = "{\"error\":\"Duplicate request\",\"message\":\"A request with this Idempotency-Key was already submitted.\"}"
                            .getBytes(StandardCharsets.UTF_8);
                    DataBuffer buffer = exchange.getResponse().bufferFactory().wrap(body);
                    return exchange.getResponse().writeWith(Mono.just(buffer));
                });
    }

    @Override
    public int getOrder() {
        return -50;
    }
}
