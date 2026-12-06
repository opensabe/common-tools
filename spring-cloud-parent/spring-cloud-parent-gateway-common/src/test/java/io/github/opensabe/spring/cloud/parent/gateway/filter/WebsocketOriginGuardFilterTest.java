/*
 * Copyright 2026 opensabe-tech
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
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;

import io.github.opensabe.spring.cloud.parent.gateway.config.WebsocketOriginProperties;
import reactor.core.publisher.Mono;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.cloud.gateway.support.ServerWebExchangeUtils.GATEWAY_REQUEST_URL_ATTR;
import static org.springframework.http.HttpHeaders.ORIGIN;
import static org.springframework.http.HttpHeaders.UPGRADE;

class WebsocketOriginGuardFilterTest {

    @Test
    void defaultAllowsSameOriginOnly() {
        WebsocketOriginGuardFilter filter = newFilter(new WebsocketOriginProperties());
        assertThat(filter.isOriginAllowed(MockServerHttpRequest.get("http://gateway.example/ws").build())).isTrue();
        assertThat(filter.isOriginAllowed(originRequest("http://gateway.example"))).isTrue();
        assertThat(filter.isOriginAllowed(originRequest("https://gateway.example"))).isFalse();
        assertThat(filter.isOriginAllowed(originRequest("http://evil.example"))).isFalse();
    }

    @Test
    void configuredOriginsAreAllowed() {
        WebsocketOriginProperties properties = new WebsocketOriginProperties();
        properties.setAllowedOrigins(List.of("https://app.allowed.example"));
        WebsocketOriginGuardFilter filter = newFilter(properties);

        assertThat(filter.isOriginAllowed(originRequest("http://gateway.example"))).isTrue();
        assertThat(filter.isOriginAllowed(originRequest("https://app.allowed.example"))).isTrue();
        assertThat(filter.isOriginAllowed(originRequest("https://other.allowed.example"))).isFalse();
    }

    @Test
    void configuredOriginPatternsAreAllowed() {
        WebsocketOriginProperties properties = new WebsocketOriginProperties();
        properties.setAllowedOriginPatterns(List.of("https://*.allowed.example"));
        WebsocketOriginGuardFilter filter = newFilter(properties);

        assertThat(filter.isOriginAllowed(originRequest("http://gateway.example"))).isTrue();
        assertThat(filter.isOriginAllowed(originRequest("https://app.allowed.example"))).isTrue();
        assertThat(filter.isOriginAllowed(originRequest("https://allowed.example.evil"))).isFalse();
    }

    @Test
    void wildcardAllowsAllOrigins() {
        WebsocketOriginProperties properties = new WebsocketOriginProperties();
        properties.setAllowedOriginPatterns(List.of("*"));
        WebsocketOriginGuardFilter filter = newFilter(properties);
        assertThat(filter.isOriginAllowed(originRequest("http://evil.example"))).isTrue();
    }

    @Test
    void crossOriginHandshakeIsRejected() {
        WebsocketOriginGuardFilter filter = newFilter(new WebsocketOriginProperties());
        MockServerWebExchange exchange = MockServerWebExchange.from(originRequest("http://evil.example"));
        exchange.getAttributes().put(GATEWAY_REQUEST_URL_ATTR, URI.create("ws://backend/ws"));
        AtomicBoolean chained = new AtomicBoolean(false);
        GatewayFilterChain chain = ex -> {
            chained.set(true);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(chained.get()).isFalse();
    }

    @Test
    void nonWebSocketRequestsPassThrough() {
        WebsocketOriginGuardFilter filter = newFilter(new WebsocketOriginProperties());
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("http://gateway.example/api")
                        .header(ORIGIN, "http://evil.example")
                        .build());
        exchange.getAttributes().put(GATEWAY_REQUEST_URL_ATTR, URI.create("http://backend/api"));
        AtomicBoolean chained = new AtomicBoolean(false);
        GatewayFilterChain chain = ex -> {
            chained.set(true);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isNull();
        assertThat(chained.get()).isTrue();
    }

    @Test
    void nullGatewayRequestUrlPassesThrough() {
        WebsocketOriginGuardFilter filter = newFilter(new WebsocketOriginProperties());
        MockServerWebExchange exchange = MockServerWebExchange.from(originRequest("http://evil.example"));
        AtomicBoolean chained = new AtomicBoolean(false);
        GatewayFilterChain chain = ex -> {
            chained.set(true);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isNull();
        assertThat(chained.get()).isTrue();
    }

    @Test
    void httpUpgradeToWebSocketIsGuarded() {
        WebsocketOriginGuardFilter filter = newFilter(new WebsocketOriginProperties());
        MockServerWebExchange exchange = MockServerWebExchange.from(originRequest("http://evil.example"));
        exchange.getAttributes().put(GATEWAY_REQUEST_URL_ATTR, URI.create("http://backend/ws"));
        AtomicBoolean chained = new AtomicBoolean(false);
        GatewayFilterChain chain = ex -> {
            chained.set(true);
            return Mono.empty();
        };

        filter.filter(exchange, chain).block();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
        assertThat(chained.get()).isFalse();
    }

    @Test
    void orderIsBeforeInternalCallOutboundAndWebsocketRouting() {
        assertThat(WebsocketOriginGuardFilter.ORDER)
                .isLessThan(InternalCallOutboundGatewayFilter.ORDER)
                .isLessThan(Ordered.LOWEST_PRECEDENCE - 1);
    }

    private static WebsocketOriginGuardFilter newFilter(WebsocketOriginProperties properties) {
        return new WebsocketOriginGuardFilter(properties);
    }

    private static MockServerHttpRequest originRequest(String origin) {
        return MockServerHttpRequest.get("http://gateway.example/ws")
                .header(UPGRADE, "WebSocket")
                .header(ORIGIN, origin)
                .header(HttpHeaders.HOST, "gateway.example")
                .build();
    }
}
