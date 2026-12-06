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
package io.github.opensabe.spring.cloud.parent.gateway.env;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * CVE-2026-59426: disable global LocalResponseCache unless the app explicitly configures it.
 */
public class GatewaySecurityDefaultsEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    public static final String PROPERTY_SOURCE_NAME = "opensabeGatewaySecurityDefaults";

    static final String WEBFLUX_GLOBAL_CACHE =
            "spring.cloud.gateway.server.webflux.global-filter.local-response-cache.enabled";
    static final String LEGACY_GLOBAL_CACHE =
            "spring.cloud.gateway.global-filter.local-response-cache.enabled";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        Map<String, Object> defaults = new LinkedHashMap<>(2);
        if (environment.getProperty(WEBFLUX_GLOBAL_CACHE) == null) {
            defaults.put(WEBFLUX_GLOBAL_CACHE, "false");
        }
        if (environment.getProperty(LEGACY_GLOBAL_CACHE) == null) {
            defaults.put(LEGACY_GLOBAL_CACHE, "false");
        }
        if (!defaults.isEmpty()) {
            environment.getPropertySources().addLast(new MapPropertySource(PROPERTY_SOURCE_NAME, defaults));
        }
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }
}
