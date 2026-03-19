package com.paymentgateway.gateway.filter;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.List;

@Component
@Slf4j
public class AuthFilter implements GlobalFilter, Ordered {

    private static final List<String> SKIP_PATHS = List.of(
            "/api/v1/merchants/register",
            "/health",
            "/actuator"
    );

    @Value("${jwt.secret}")
    private String jwtSecret;

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest request = exchange.getRequest();
        String path = request.getPath().value();
        String method = request.getMethod().name();

        // Skip auth for certain paths
        if (shouldSkipAuth(path, method)) {
            return chain.filter(exchange);
        }

        String authHeader = request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION);

        if (authHeader == null || authHeader.isBlank()) {
            return unauthorized(exchange, "Missing Authorization header");
        }

        if (authHeader.startsWith("Bearer ")) {
            String token = authHeader.substring(7);

            // Check if it's an API key (starts with pk_ or sk_)
            if (token.startsWith("pk_") || token.startsWith("sk_")) {
                return handleApiKey(exchange, chain, token);
            }

            // Otherwise treat as JWT
            return handleJwt(exchange, chain, token);
        }

        return unauthorized(exchange, "Invalid Authorization format");
    }

    private Mono<Void> handleJwt(ServerWebExchange exchange, GatewayFilterChain chain, String token) {
        try {
            SecretKey key = Keys.hmacShaKeyFor(jwtSecret.getBytes(StandardCharsets.UTF_8));
            Claims claims = Jwts.parser()
                    .verifyWith(key)
                    .build()
                    .parseSignedClaims(token)
                    .getPayload();

            ServerHttpRequest.Builder requestBuilder = exchange.getRequest().mutate();

            String merchantId = claims.get("merchantId", String.class);
            if (merchantId != null) {
                requestBuilder.header("X-Merchant-Id", merchantId);
            }

            String userId = claims.get("userId", String.class);
            if (userId != null) {
                requestBuilder.header("X-User-Id", userId);
            }

            String subject = claims.getSubject();
            if (subject != null && merchantId == null && userId == null) {
                requestBuilder.header("X-User-Id", subject);
            }

            ServerWebExchange mutatedExchange = exchange.mutate()
                    .request(requestBuilder.build())
                    .build();

            return chain.filter(mutatedExchange);
        } catch (Exception e) {
            log.warn("JWT validation failed: {}", e.getMessage());
            return unauthorized(exchange, "Invalid or expired JWT token");
        }
    }

    private Mono<Void> handleApiKey(ServerWebExchange exchange, GatewayFilterChain chain, String apiKey) {
        // For API keys: extract merchant ID from X-Merchant-Id header if provided,
        // or pass through for downstream validation
        String merchantIdHeader = exchange.getRequest().getHeaders().getFirst("X-Merchant-Id");

        ServerHttpRequest.Builder requestBuilder = exchange.getRequest().mutate();

        if (merchantIdHeader != null) {
            requestBuilder.header("X-Merchant-Id", merchantIdHeader);
        } else {
            // Pass the API key marker for downstream services to verify
            log.debug("API key auth: forwarding request without merchant-id header resolution");
        }

        ServerWebExchange mutatedExchange = exchange.mutate()
                .request(requestBuilder.build())
                .build();

        return chain.filter(mutatedExchange);
    }

    private boolean shouldSkipAuth(String path, String method) {
        if (path.startsWith("/health") || path.startsWith("/actuator")) {
            return true;
        }
        if (path.startsWith("/webhooks")) {
            return true;
        }
        if (path.equals("/api/v1/merchants/register") && "POST".equals(method)) {
            return true;
        }
        return false;
    }

    private Mono<Void> unauthorized(ServerWebExchange exchange, String message) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(HttpStatus.UNAUTHORIZED);
        response.getHeaders().set("Content-Type", "application/json");
        log.warn("Unauthorized request to {}: {}", exchange.getRequest().getPath(), message);
        var body = "{\"success\":false,\"message\":\"" + message + "\"}";
        var buffer = response.bufferFactory().wrap(body.getBytes(StandardCharsets.UTF_8));
        return response.writeWith(Mono.just(buffer));
    }

    @Override
    public int getOrder() {
        return -100;
    }
}
