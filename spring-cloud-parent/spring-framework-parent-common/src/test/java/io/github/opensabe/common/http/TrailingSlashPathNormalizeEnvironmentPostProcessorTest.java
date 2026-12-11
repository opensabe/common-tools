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
package io.github.opensabe.common.http;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.boot.logging.DeferredLogFactory;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.core.io.support.SpringFactoriesLoader;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

class TrailingSlashPathNormalizeEnvironmentPostProcessorTest {

    private static final DeferredLogFactory IMMEDIATE_LOG = destination -> destination.get();

    private final TrailingSlashPathNormalizeEnvironmentPostProcessor processor =
            new TrailingSlashPathNormalizeEnvironmentPostProcessor(IMMEDIATE_LOG);

    @Test
    void stripTrailingSlashHelper() {
        assertThat(TrailingSlashPathNormalizeEnvironmentPostProcessor.stripTrailingSlash(null)).isNull();
        assertThat(TrailingSlashPathNormalizeEnvironmentPostProcessor.stripTrailingSlash("/")).isEqualTo("/");
        assertThat(TrailingSlashPathNormalizeEnvironmentPostProcessor.stripTrailingSlash("/actuator/"))
                .isEqualTo("/actuator");
        assertThat(TrailingSlashPathNormalizeEnvironmentPostProcessor.stripTrailingSlash("status/"))
                .isEqualTo("status");
        assertThat(TrailingSlashPathNormalizeEnvironmentPostProcessor.stripTrailingSlash("status"))
                .isEqualTo("status");
    }

    @Test
    void normalizesKnownKeys() {
        MockEnvironment env = new MockEnvironment()
                .withProperty("management.endpoints.web.base-path", "/manage/")
                .withProperty("spring.h2.console.enabled", "true")
                .withProperty("spring.h2.console.path", "/h2/")
                .withProperty("management.endpoints.web.path-mapping.health", "status/")
                .withProperty("management.endpoint.health.group.readiness.additional-path", "ready/");
        processor.postProcessEnvironment(env, new SpringApplication());

        assertThat(env.getProperty("management.endpoints.web.base-path")).isEqualTo("/manage");
        assertThat(env.getProperty("spring.h2.console.path")).isEqualTo("/h2");
        assertThat(env.getProperty("management.endpoints.web.path-mapping.health")).isEqualTo("status");
        assertThat(env.getProperty("management.endpoint.health.group.readiness.additional-path")).isEqualTo("ready");
        assertThat(env.getPropertySources()
                .contains(TrailingSlashPathNormalizeEnvironmentPostProcessor.PROPERTY_SOURCE_NAME)).isTrue();
    }

    @Test
    void skipsH2PathWhenConsoleDisabledEvenWithUnresolvedPlaceholder() {
        MockEnvironment env = new MockEnvironment()
                .withProperty("spring.h2.console.enabled", "false")
                .withProperty("spring.h2.console.path", "${H2_CONSOLE_PATH}");
        assertThatCode(() -> processor.postProcessEnvironment(env, new SpringApplication()))
                .doesNotThrowAnyException();
        assertThat(env.getPropertySources()
                .contains(TrailingSlashPathNormalizeEnvironmentPostProcessor.PROPERTY_SOURCE_NAME)).isFalse();
    }

    @Test
    void normalizesEnvironmentVariableStyleKeys() {
        MockEnvironment env = new MockEnvironment()
                .withProperty("MANAGEMENT_ENDPOINTS_WEB_PATHMAPPING_HEALTH", "status/")
                .withProperty("MANAGEMENT_ENDPOINT_HEALTH_GROUP_READINESS_ADDITIONALPATH", "ready/");
        processor.postProcessEnvironment(env, new SpringApplication());

        assertThat(env.getProperty("management.endpoints.web.path-mapping.health")).isEqualTo("status");
        assertThat(env.getProperty("management.endpoint.health.group.readiness.additional-path")).isEqualTo("ready");
    }

    @Test
    void earlyPassSkipsPlaceholdersInitializerNormalizesAfterBootstrapValuesAppear() {
        MockEnvironment env = new MockEnvironment()
                .withProperty("management.endpoints.web.path-mapping.health", "${remote.health.path}");
        processor.postProcessEnvironment(env, new SpringApplication());
        assertThat(env.getPropertySources()
                .contains(TrailingSlashPathNormalizeEnvironmentPostProcessor.PROPERTY_SOURCE_NAME)).isFalse();

        env.withProperty("remote.health.path", "status/");
        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        context.setEnvironment(env);
        new TrailingSlashPathNormalizeApplicationContextInitializer().initialize(context);
        context.close();

        assertThat(env.getProperty("management.endpoints.web.path-mapping.health")).isEqualTo("status");
    }

    @Test
    void initializerRebuildsLiteralOverridesAfterEarlyPass() {
        MockEnvironment env = new MockEnvironment()
                .withProperty("management.endpoints.web.base-path", "/manage/")
                .withProperty("spring.h2.console.enabled", "true")
                .withProperty("spring.h2.console.path", "/h2/");
        processor.postProcessEnvironment(env, new SpringApplication());
        assertThat(env.getProperty("management.endpoints.web.base-path")).isEqualTo("/manage");
        assertThat(env.getProperty("spring.h2.console.path")).isEqualTo("/h2");

        AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
        context.setEnvironment(env);
        new TrailingSlashPathNormalizeApplicationContextInitializer().initialize(context);
        context.close();

        assertThat(env.getProperty("management.endpoints.web.base-path")).isEqualTo("/manage");
        assertThat(env.getProperty("spring.h2.console.path")).isEqualTo("/h2");
        assertThat(env.getPropertySources()
                .contains(TrailingSlashPathNormalizeEnvironmentPostProcessor.PROPERTY_SOURCE_NAME)).isTrue();
    }

    @Test
    void resolveCanonicalKeySupportsRelaxedNames() {
        assertThat(TrailingSlashPathNormalizeEnvironmentPostProcessor
                .resolveCanonicalKey("management.endpoints.web.path-mapping.health"))
                .isEqualTo("management.endpoints.web.path-mapping.health");
        assertThat(TrailingSlashPathNormalizeEnvironmentPostProcessor
                .resolveCanonicalKey("MANAGEMENT_ENDPOINTS_WEB_PATHMAPPING_INFO"))
                .isEqualTo("management.endpoints.web.path-mapping.info");
        assertThat(TrailingSlashPathNormalizeEnvironmentPostProcessor
                .resolveCanonicalKey("MANAGEMENT_ENDPOINT_HEALTH_GROUP_LIVENESS_ADDITIONALPATH"))
                .isEqualTo("management.endpoint.health.group.liveness.additional-path");
        assertThat(TrailingSlashPathNormalizeEnvironmentPostProcessor
                .resolveCanonicalKey("unrelated.property")).isNull();
    }

    @Test
    void registeredInSpringFactories() {
        ClassLoader cl = TrailingSlashPathNormalizeEnvironmentPostProcessor.class.getClassLoader();
        List<String> epp = SpringFactoriesLoader.loadFactoryNames(EnvironmentPostProcessor.class, cl);
        List<String> initializers = SpringFactoriesLoader.loadFactoryNames(ApplicationContextInitializer.class, cl);
        assertThat(epp).contains(TrailingSlashPathNormalizeEnvironmentPostProcessor.class.getName());
        assertThat(initializers).contains(TrailingSlashPathNormalizeApplicationContextInitializer.class.getName());

        List<EnvironmentPostProcessor> loaded = SpringFactoriesLoader.forDefaultResourceLocation(cl)
                .load(EnvironmentPostProcessor.class,
                        SpringFactoriesLoader.ArgumentResolver.of(DeferredLogFactory.class, IMMEDIATE_LOG));
        assertThat(loaded).anyMatch(TrailingSlashPathNormalizeEnvironmentPostProcessor.class::isInstance);
    }

    @Test
    void noPropertySourceWhenNothingToNormalize() {
        MockEnvironment env = new MockEnvironment()
                .withProperty("management.endpoints.web.base-path", "/manage");
        processor.postProcessEnvironment(env, new SpringApplication());
        assertThat(env.getPropertySources()
                .contains(TrailingSlashPathNormalizeEnvironmentPostProcessor.PROPERTY_SOURCE_NAME)).isFalse();
    }
}
