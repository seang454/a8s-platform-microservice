package co.istad.gateway_server.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@RestController
@RequestMapping("/fallback")
@RequiredArgsConstructor
@Slf4j
public class FallbackController {

    private final ReactiveRedisTemplate<String, String> redisTemplate;
    private final ObjectMapper objectMapper;

    /**
     * Generic Circuit Breaker Fallback handler for all A8S microservices.
     * Handles any HTTP method (GET, POST, PUT, DELETE, etc.) when a downstream service is down.
     * If the service is down, it first attempts to read a cached copy from Redis (for GET).
     * Otherwise, it returns a clean JSON 503 Service Unavailable response.
     */
    @RequestMapping("/**")
    public Mono<ResponseEntity<Map<String, Object>>> handleFallback(ServerWebExchange exchange) {
        String path = exchange.getRequest().getPath().value();
        String originalPath = path.replaceFirst("^/fallback", "");

        log.warn("Circuit Breaker triggered for route: {}. Checking Redis cache...", originalPath);

        return redisTemplate.opsForValue()
                .get(originalPath)
                .flatMap(json -> {
                    try {
                        Object cachedData = objectMapper.readValue(json, Object.class);
                        Map<String, Object> body = new HashMap<>();
                        body.put("source", "redis-cache");
                        body.put("data", cachedData);
                        log.info("Serving fallback response from Redis cache for: {}", originalPath);
                        return Mono.just(ResponseEntity.ok(body));
                    } catch (Exception ex) {
                        return Mono.empty();
                    }
                })
                .switchIfEmpty(Mono.fromCallable(() -> {
                    log.error("No cache found for {}. Returning 503 Service Unavailable.", originalPath);
                    Map<String, Object> errorBody = new HashMap<>();
                    errorBody.put("timestamp", Instant.now().toString());
                    errorBody.put("status", HttpStatus.SERVICE_UNAVAILABLE.value());
                    errorBody.put("error", "Service Unavailable");
                    errorBody.put("message", "The target A8S microservice is temporarily unavailable. Circuit breaker activated.");
                    errorBody.put("path", originalPath);
                    return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE).body(errorBody);
                }));
    }
}
