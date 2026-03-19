package com.paymentgateway.gateway.filter;

import lombok.extern.slf4j.Slf4j;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.data.redis.core.ReactiveRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

@Component
@Slf4j
public class RateLimitFilter implements GlobalFilter, Ordered {

    private static final int POST_PAYMENT_LIMIT = 100;
    private static final int GET_LIMIT = 500;
    private static final Duration WINDOW = Duration.ofMinutes(1);

    private final ReactiveRedisTemplate<String, String> redisTemplate;

    public RateLimitFilter(ReactiveRedisTemplate<String, String> redisTemplate) {
        this.redisTemplate = redisTemplate;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String merchantId = request.getHeaders().getFirst("X-Merchant-Id");

        if (merchantId == null) {
            return chain.filter(exchange);
        }

        String path = request.getPath().value();
        String method = request.getMethod().name();
        int limit = "POST".equals(method) && path.contains("/payments") ? POST_PAYMENT_LIMIT : GET_LIMIT;

        String key = "rate_limit:" + merchantId + ":" + path;

        return redisTemplate.opsForValue().increment(key)
                .flatMap(count -> {
                    if (count == 1) {
                        return redisTemplate.expire(key, WINDOW)
                                .thenReturn(count);
                    }
                    return Mono.just(count);
                })
                .flatMap(count -> {
                    if (count > limit) {
                        log.warn("Rate limit exceeded for merchantId={}, path={}, count={}", merchantId, path, count);
                        return rateLimitExceeded(exchange, limit);
                    }
                    return chain.filter(exchange);
                })
                .onErrorResume(e -> {
                    log.error("Rate limit filter error: {}", e.getMessage());
                    return chain.filter(exchange);
                });
    }

    private Mono<Void> rateLimitExceeded(ServerWebExchange exchange, int limit) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.TOO_MANY_REQUESTS);
        response.getHeaders().set("Content-Type", "application/json");
        response.getHeaders().set("Retry-After", "60");
        response.getHeaders().set("X-RateLimit-Limit", String.valueOf(limit));

        String body = "{\"success\":false,\"message\":\"Rate limit exceeded. Please retry after 60 seconds.\"}";
        var buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return -90;
    }
}
