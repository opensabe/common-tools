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

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.boot.logging.DeferredLogFactory;
import org.springframework.core.io.support.SpringFactoriesLoader;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

class GatewaySecurityDefaultsEnvironmentPostProcessorTest {

    private static final DeferredLogFactory IMMEDIATE_LOG = destination -> destination.get();

    private final GatewaySecurityDefaultsEnvironmentPostProcessor processor =
            new GatewaySecurityDefaultsEnvironmentPostProcessor(IMMEDIATE_LOG);

    @Test
    void setsFalseWhenUnset() {
        MockEnvironment env = new MockEnvironment();
        processor.postProcessEnvironment(env, new SpringApplication());
        assertThat(env.getProperty(GatewaySecurityDefaultsEnvironmentPostProcessor.WEBFLUX_GLOBAL_CACHE))
                .isEqualTo("false");
        assertThat(env.getProperty(GatewaySecurityDefaultsEnvironmentPostProcessor.LEGACY_GLOBAL_CACHE))
                .isEqualTo("false");
    }

    @Test
    void respectsExplicitWebfluxTrueAndStillDefaultsLegacy() {
        MockEnvironment env = new MockEnvironment()
                .withProperty(GatewaySecurityDefaultsEnvironmentPostProcessor.WEBFLUX_GLOBAL_CACHE, "true");
        processor.postProcessEnvironment(env, new SpringApplication());
        assertThat(env.getProperty(GatewaySecurityDefaultsEnvironmentPostProcessor.WEBFLUX_GLOBAL_CACHE))
                .isEqualTo("true");
        assertThat(env.getProperty(GatewaySecurityDefaultsEnvironmentPostProcessor.LEGACY_GLOBAL_CACHE))
                .isEqualTo("false");
        assertThat(env.getPropertySources()
                .contains(GatewaySecurityDefaultsEnvironmentPostProcessor.PROPERTY_SOURCE_NAME)).isTrue();
    }

    @Test
    void respectsExplicitLegacyFalseAndStillDefaultsWebflux() {
        MockEnvironment env = new MockEnvironment()
                .withProperty(GatewaySecurityDefaultsEnvironmentPostProcessor.LEGACY_GLOBAL_CACHE, "false");
        processor.postProcessEnvironment(env, new SpringApplication());
        assertThat(env.getProperty(GatewaySecurityDefaultsEnvironmentPostProcessor.LEGACY_GLOBAL_CACHE))
                .isEqualTo("false");
        assertThat(env.getProperty(GatewaySecurityDefaultsEnvironmentPostProcessor.WEBFLUX_GLOBAL_CACHE))
                .isEqualTo("false");
    }

    @Test
    void noPropertySourceWhenBothExplicit() {
        MockEnvironment env = new MockEnvironment()
                .withProperty(GatewaySecurityDefaultsEnvironmentPostProcessor.WEBFLUX_GLOBAL_CACHE, "true")
                .withProperty(GatewaySecurityDefaultsEnvironmentPostProcessor.LEGACY_GLOBAL_CACHE, "true");
        processor.postProcessEnvironment(env, new SpringApplication());
        assertThat(env.getPropertySources()
                .contains(GatewaySecurityDefaultsEnvironmentPostProcessor.PROPERTY_SOURCE_NAME)).isFalse();
    }

    @Test
    void registeredInSpringFactories() {
        ClassLoader cl = GatewaySecurityDefaultsEnvironmentPostProcessor.class.getClassLoader();
        List<String> names = SpringFactoriesLoader.loadFactoryNames(EnvironmentPostProcessor.class, cl);
        assertThat(names).contains(GatewaySecurityDefaultsEnvironmentPostProcessor.class.getName());

        List<EnvironmentPostProcessor> loaded = SpringFactoriesLoader.forDefaultResourceLocation(cl)
                .load(EnvironmentPostProcessor.class,
                        SpringFactoriesLoader.ArgumentResolver.of(DeferredLogFactory.class, IMMEDIATE_LOG));
        assertThat(loaded).anyMatch(GatewaySecurityDefaultsEnvironmentPostProcessor.class::isInstance);
    }
}
