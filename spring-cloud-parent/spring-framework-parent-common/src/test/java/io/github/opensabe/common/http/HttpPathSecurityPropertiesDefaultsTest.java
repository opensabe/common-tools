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

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.context.properties.bind.Bindable;
import org.springframework.boot.context.properties.bind.Binder;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;

class HttpPathSecurityPropertiesDefaultsTest {

    @Test
    void defaultsFavorRejectingSemicolonAndKeepingPathContent() {
        HttpPathSecurityProperties properties = new HttpPathSecurityProperties();
        assertThat(properties.getRejectSemicolon().isEnabled()).isTrue();
        assertThat(properties.isKeepSemicolonInPath()).isTrue();
    }

    @Test
    void bindsRelaxedNames() {
        MockEnvironment env = new MockEnvironment()
                .withProperty("opensabe.http.reject-semicolon.enabled", "false")
                .withProperty("opensabe.http.keep-semicolon-in-path", "false");
        HttpPathSecurityProperties properties = Binder.get(env)
                .bind("opensabe.http", Bindable.of(HttpPathSecurityProperties.class))
                .orElseThrow(() -> new IllegalStateException("bind failed"));
        assertThat(properties.getRejectSemicolon().isEnabled()).isFalse();
        assertThat(properties.isKeepSemicolonInPath()).isFalse();
    }

    @Test
    void autoConfigurationRegistersPropertiesBean() {
        new ApplicationContextRunner()
                .withConfiguration(AutoConfigurations.of(HttpPathSecurityAutoConfiguration.class))
                .run(context -> assertThat(context).hasSingleBean(HttpPathSecurityProperties.class));
    }
}
