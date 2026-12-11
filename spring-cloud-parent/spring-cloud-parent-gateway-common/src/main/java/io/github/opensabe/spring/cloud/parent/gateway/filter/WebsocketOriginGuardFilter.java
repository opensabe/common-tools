/*
 * Copyright 2025 opensabe-tech
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.github.opensabe.spring.cloud.parent.gateway.filter;

import java.net.URI;
import java.util.Locale;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsUtils;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.util.UriComponentsBuilder;

import io.github.opensabe.spring.cloud.parent.gateway.config.WebsocketOriginProperties;
import lombok.extern.log4j.Log4j2;
import reactor.core.publisher.Mono;

import static org.springframework.cloud.gateway.support.ServerWebExchangeUtils.GATEWAY_REQUEST_URL_ATTR;
import static org.springframework.cloud.gateway.support.ServerWebExchangeUtils.containsEncodedParts;

/**
 * CVE-2026-59428: reject cross-origin WebSocket handshakes by default, mirroring
 * Spring Cloud Gateway's fixed WebsocketRoutingFilter behavior.
 */
@Log4j2
@Component
@ConditionalOnProperty(
        prefix = "opensabe.gateway.websocket.origin-check",
        name = "enabled",
        havingValue = "true",
        matchIfMissing = true
)
public class WebsocketOriginGuardFilter implements GlobalFilter, Ordered {

    /**
     * Before WebsocketRoutingFilter ({@code LOWEST_PRECEDENCE - 1}) and
     * {@link InternalCallOutboundGatewayFilter} ({@code LOWEST_PRECEDENCE - 2}).
     */
    public static final int ORDER = Ordered.LOWEST_PRECEDENCE - 3;

    private final CorsConfiguration corsConfiguration = new CorsConfiguration();

    public WebsocketOriginGuardFilter(WebsocketOriginProperties properties) {
        this.corsConfiguration.setAllowedOrigins(properties.getAllowedOrigins());
        this.corsConfiguration.setAllowedOriginPatterns(properties.getAllowedOriginPatterns());
        int origins = properties.getAllowedOrigins() == null ? 0 : properties.getAllowedOrigins().size();
        int patterns = properties.getAllowedOriginPatterns() == null ? 0 : properties.getAllowedOriginPatterns().size();
        log.info("WebsocketOriginGuardFilter active (CVE-2026-59428): reject cross-origin WS handshakes; "
                        + "allowed-origins={}, allowed-origin-patterns={} (missing Origin still allowed)",
                origins, patterns);
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        URI requestUrl = resolveWebSocketRequestUrl(exchange);
        if (requestUrl == null) {
            return chain.filter(exchange);
        }
        String scheme = requestUrl.getScheme();
        if (scheme == null) {
            return chain.filter(exchange);
        }
        scheme = scheme.toLowerCase(Locale.ROOT);
        if (!"ws".equals(scheme) && !"wss".equals(scheme)) {
            return chain.filter(exchange);
        }
        if (!isOriginAllowed(exchange.getRequest())) {
            if (log.isDebugEnabled()) {
                log.debug("Rejecting WebSocket handshake from origin {} to {}",
                        exchange.getRequest().getHeaders().getOrigin(), requestUrl);
            }
            exchange.getResponse().setStatusCode(HttpStatus.FORBIDDEN);
            return exchange.getResponse().setComplete();
        }
        return chain.filter(exchange);
    }

    boolean isOriginAllowed(ServerHttpRequest request) {
        if (!CorsUtils.isCorsRequest(request)) {
            return true;
        }
        return this.corsConfiguration.checkOrigin(request.getHeaders().getOrigin()) != null;
    }

    private static URI resolveWebSocketRequestUrl(ServerWebExchange exchange) {
        URI requestUrl = exchange.getAttribute(GATEWAY_REQUEST_URL_ATTR);
        if (requestUrl == null) {
            return null;
        }
        String scheme = requestUrl.getScheme() == null ? "" : requestUrl.getScheme().toLowerCase(Locale.ROOT);
        String upgrade = exchange.getRequest().getHeaders().getUpgrade();
        if ("WebSocket".equalsIgnoreCase(upgrade) && ("http".equals(scheme) || "https".equals(scheme))) {
            String wsScheme = "http".equals(scheme) ? "ws" : "wss";
            boolean encoded = containsEncodedParts(requestUrl);
            return UriComponentsBuilder.fromUri(requestUrl).scheme(wsScheme).build(encoded).toUri();
        }
        return requestUrl;
    }

    @Override
    public int getOrder() {
        return ORDER;
    }
}
