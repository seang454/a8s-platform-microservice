package co.istad.gateway_server.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.reactivestreams.Publisher;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferFactory;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.http.server.reactive.ServerHttpResponseDecorator;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

@Component
@RequiredArgsConstructor
@Slf4j // log
public class ResponseCacheFilterConfig implements GlobalFilter, Ordered {

    private static final Duration CACHE_TTL = Duration.ofMinutes(10);

// When Spring Boot starts up, it scans your dependencies "implementation 'org.springframework.boot:spring-boot-starter-data-redis-reactive'"
// .    -- Seeing this library on your classpath triggers Spring Boot's internal code to automatically create the ReactiveRedisTemplate bean.
//    application.yaml (host, port, db)
//            │
//            ▼
//    ReactiveRedisConnectionFactory (Lettuce connects to Redis)
//            │
//            ▼
//   @Bean ReactiveRedisTemplate<String, String> (RedisConfig.java OR Spring Boot Auto-Config)
//            │
//            ▼
//    Injected via @RequiredArgsConstructor into ResponseCacheFilterConfig / FallbackController

    private final ReactiveRedisTemplate<String, String> redisTemplate;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {

        // /pipeline-service/client/account/secured
        String path = exchange.getRequest().getPath().value();

        // Only cache GET requests
        if (!"GET".equals(exchange.getRequest().getMethod().name())) {
            return chain.filter(exchange);
        }

        // Skip caching for sensitive or infrastructure paths
        if (path.contains("/actuator") || 
            path.contains("/fallback") || 
            path.contains("/oauth2") || 
            path.contains("/login") || 
            path.contains("/auth")) {
            return chain.filter(exchange);
        }

        // Logic here ...

        String cacheKey = path;

        ServerHttpResponse originalResponse = exchange.getResponse();
        /*
        This is reason we use DataBufferFactory
          Imagine the HTTP response is a letter in an envelope:
              The Gateway only moves sealed envelopes (DataBuffer):
                Spring WebFlux doesn't read the letter; it just passes the envelope directly from the microservice to the client.

              Redis needs a photo of the text (String):
                To save the response into Redis, you have to open the envelope and scan the pages.
                👉 bufferFactory.join() gathers all the loose pages into one stack so you can read and copy them into Redis.

              Once opened and read, the envelope is empty (Consumed):
                If you don't repackage it, the client receives an empty envelope!
                👉 bufferFactory.wrap() puts the pages into a fresh envelope and sends it on to the client.
        * */
        DataBufferFactory bufferFactory = originalResponse.bufferFactory();

        ServerHttpResponseDecorator decoratedResponse = new ServerHttpResponseDecorator(originalResponse) {


        /*
        *
        *
* This the flow of how body (Type: Publisher) get data from respone
    1. Request arrives at Gateway
    2. ResponseCacheFilter or ResponseCacheGlobalFilter (suffixing it with "Config" is just a naming choice by whoever wrote the file but this is same) swaps response with -> decoratedResponse
    3. NettyRoutingFilter forwards request to -> pipeline-service (lb://pipeline)
    4. pipeline-service replies with HTTP bytes
    5. Netty receives bytes and calls -> exchange.getResponse().writeWith(bytes)
    6. YOUR writeWith(body) intercepts it!  <-- 'body' contains the bytes here


        *
[Downstream Microservice] (e.g., account-service)
    │
    │ sends HTTP response bytes
    ▼
body (Type: Publisher)
    │
    │ cast to Flux
    ▼
fluxBody (Type: Flux)
    │
    │ .buffer() collects all chunks into a List
    ▼
dataBuffers (List<DataBuffer>)
    │
    │ bufferFactory.join(dataBuffers) merges them
    ▼
joinedBuffer
    │
    │ joinedBuffer.read(content)
    ▼
byte[] content ──► new String(content) ──► Saved to Redis!
        * */
            @Override
            public Mono<Void> writeWith(Publisher<? extends DataBuffer> body) {
                if (body instanceof Flux) {
                    Flux<? extends DataBuffer> fluxBody = (Flux<? extends DataBuffer>) body;

                    return super.writeWith(fluxBody.buffer().map(dataBuffers -> {
                        // Combine all data buffers
                        DataBuffer joinedBuffer = bufferFactory.join(dataBuffers);
                        byte[] content = new byte[joinedBuffer.readableByteCount()];
                        joinedBuffer.read(content);
                        DataBufferUtils.release(joinedBuffer);

                        // Cache the response if status is OK
                        HttpStatus statusCode = (HttpStatus) getDelegate().getStatusCode();
                        if (statusCode != null && statusCode.is2xxSuccessful()) {
                            String responseBody = new String(content, StandardCharsets.UTF_8);
                            cacheResponse(cacheKey, responseBody).subscribe(); // This where we read all data we convert above to catch redis
                        }

                        return bufferFactory.wrap(content);
                    }));
                }
                return super.writeWith(body);
            }
        };
        return chain.filter(exchange.mutate().response(decoratedResponse).build());
    }


    private Mono<Boolean> cacheResponse(String key, String data) {
        return redisTemplate.opsForValue()
                .set(key, data, CACHE_TTL)
                .doOnSuccess(result ->
                        System.out.println("Cached response for key: " + key))
                .doOnError(error ->
                        System.err.println("Failed to cache response: " + error.getMessage()));
    }

    @Override
    public int getOrder() {
        return -2; // Execute before other filters
    }
}
