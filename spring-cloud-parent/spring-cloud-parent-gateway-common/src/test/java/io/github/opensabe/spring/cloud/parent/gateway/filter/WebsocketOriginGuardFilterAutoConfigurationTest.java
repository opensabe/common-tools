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

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

import io.github.opensabe.spring.cloud.parent.gateway.config.WebsocketOriginProperties;

import static org.assertj.core.api.Assertions.assertThat;

class WebsocketOriginGuardFilterAutoConfigurationTest {

    private final ReactiveWebApplicationContextRunner runner = new ReactiveWebApplicationContextRunner()
            .withUserConfiguration(WsOriginTestConfiguration.class);

    @Test
    void prefixIsGatewayWebfluxWebsocket() {
        assertThat(WebsocketOriginProperties.PREFIX)
                .isEqualTo("spring.cloud.gateway.server.webflux.websocket");
    }

    @Test
    void registersByDefaultWithEmptyAllowLists() {
        runner.run(context -> {
            assertThat(context).hasSingleBean(WebsocketOriginGuardFilter.class);
            assertThat(context).hasSingleBean(WebsocketOriginProperties.class);
            WebsocketOriginProperties props = context.getBean(WebsocketOriginProperties.class);
            assertThat(props.getAllowedOrigins()).isEmpty();
            assertThat(props.getAllowedOriginPatterns()).isEmpty();
        });
    }

    @Test
    void disabledWhenOriginCheckFalse() {
        runner.withPropertyValues("opensabe.gateway.websocket.origin-check.enabled=false")
                .run(context -> {
                    assertThat(context).doesNotHaveBean(WebsocketOriginGuardFilter.class);
                    assertThat(context).hasSingleBean(WebsocketOriginProperties.class);
                });
    }

    @Test
    void bindsAllowListProperties() {
        runner.withPropertyValues(
                "spring.cloud.gateway.server.webflux.websocket.allowed-origins[0]=https://example.com",
                "spring.cloud.gateway.server.webflux.websocket.allowed-origin-patterns[0]=https://*.example.com"
        ).run(context -> {
            WebsocketOriginProperties props = context.getBean(WebsocketOriginProperties.class);
            assertThat(props.getAllowedOrigins()).containsExactly("https://example.com");
            assertThat(props.getAllowedOriginPatterns()).containsExactly("https://*.example.com");
        });
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(WebsocketOriginProperties.class)
    @Import(WebsocketOriginGuardFilter.class)
    static class WsOriginTestConfiguration {
    }
}
