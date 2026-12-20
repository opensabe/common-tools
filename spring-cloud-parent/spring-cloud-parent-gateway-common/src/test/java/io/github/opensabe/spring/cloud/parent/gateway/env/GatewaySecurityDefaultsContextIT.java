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
package io.github.opensabe.spring.cloud.parent.gateway.env;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.logging.DeferredLogFactory;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.mock.env.MockEnvironment;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Ensures EPP defaults lose to higher-precedence explicit config (consumer override contract).
 */
class GatewaySecurityDefaultsContextIT {

    private static final DeferredLogFactory IMMEDIATE_LOG = destination -> destination.get();

    @Test
    void explicitHigherPrecedenceTrueWinsOverInjectedDefault() {
        StandardEnvironment env = new StandardEnvironment();
        env.getPropertySources().addFirst(new MapPropertySource("app", Map.of(
                GatewaySecurityDefaultsEnvironmentPostProcessor.WEBFLUX_GLOBAL_CACHE, "true",
                GatewaySecurityDefaultsEnvironmentPostProcessor.LEGACY_GLOBAL_CACHE, "true"
        )));
        new GatewaySecurityDefaultsEnvironmentPostProcessor(IMMEDIATE_LOG)
                .postProcessEnvironment(env, new SpringApplication());
        assertThat(env.getProperty(GatewaySecurityDefaultsEnvironmentPostProcessor.WEBFLUX_GLOBAL_CACHE))
                .isEqualTo("true");
        assertThat(env.getPropertySources()
                .contains(GatewaySecurityDefaultsEnvironmentPostProcessor.PROPERTY_SOURCE_NAME)).isFalse();
    }

    @Test
    void unsetStillDefaultsFalseAfterCloudBumpContract() {
        MockEnvironment env = new MockEnvironment();
        new GatewaySecurityDefaultsEnvironmentPostProcessor(IMMEDIATE_LOG)
                .postProcessEnvironment(env, new SpringApplication());
        assertThat(env.getProperty(GatewaySecurityDefaultsEnvironmentPostProcessor.WEBFLUX_GLOBAL_CACHE))
                .isEqualTo("false");
        assertThat(env.getProperty(GatewaySecurityDefaultsEnvironmentPostProcessor.LEGACY_GLOBAL_CACHE))
                .isEqualTo("false");
    }
}
