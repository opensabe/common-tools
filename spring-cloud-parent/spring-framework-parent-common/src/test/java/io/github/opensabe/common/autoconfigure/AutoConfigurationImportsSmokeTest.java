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
package io.github.opensabe.common.autoconfigure;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.core.io.support.SpringFactoriesLoader;

import io.github.opensabe.common.http.HttpPathSecurityAutoConfiguration;
import io.github.opensabe.common.http.TrailingSlashPathNormalizeApplicationContextInitializer;
import io.github.opensabe.common.http.TrailingSlashPathNormalizeEnvironmentPostProcessor;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Locks AutoConfiguration.imports / spring.factories entries that consumers rely on.
 * Cross-module entries are asserted when the resource is visible on this module's classpath.
 */
class AutoConfigurationImportsSmokeTest {

    @Test
    void frameworkAutoConfigurationImportsContainHttpPathSecurity() throws Exception {
        assertThat(readClasspathResource(
                "META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports"))
                .contains(HttpPathSecurityAutoConfiguration.class.getName());
    }

    @Test
    void springFactoriesRegisterTrailingSlashEppAndInitializer() {
        List<String> epps = SpringFactoriesLoader.loadFactoryNames(
                org.springframework.boot.env.EnvironmentPostProcessor.class,
                AutoConfigurationImportsSmokeTest.class.getClassLoader());
        assertThat(epps).contains(TrailingSlashPathNormalizeEnvironmentPostProcessor.class.getName());

        List<String> initializers = SpringFactoriesLoader.loadFactoryNames(
                org.springframework.context.ApplicationContextInitializer.class,
                AutoConfigurationImportsSmokeTest.class.getClassLoader());
        assertThat(initializers).contains(TrailingSlashPathNormalizeApplicationContextInitializer.class.getName());
    }

    private static String readClasspathResource(String path) throws Exception {
        try (InputStream in = AutoConfigurationImportsSmokeTest.class.getClassLoader().getResourceAsStream(path)) {
            assertThat(in).as(path).isNotNull();
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
    }
}
