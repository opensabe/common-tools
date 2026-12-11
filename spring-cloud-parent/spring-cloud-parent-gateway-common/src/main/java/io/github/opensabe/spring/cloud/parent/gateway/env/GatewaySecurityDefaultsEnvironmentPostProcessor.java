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

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import lombok.extern.log4j.Log4j2;

/**
 * CVE-2026-59426: disable global LocalResponseCache unless the app explicitly configures it.
 */
@Log4j2
public class GatewaySecurityDefaultsEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    public static final String PROPERTY_SOURCE_NAME = "opensabeGatewaySecurityDefaults";

    static final String WEBFLUX_GLOBAL_CACHE =
            "spring.cloud.gateway.server.webflux.global-filter.local-response-cache.enabled";
    static final String LEGACY_GLOBAL_CACHE =
            "spring.cloud.gateway.global-filter.local-response-cache.enabled";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        Map<String, Object> defaults = new LinkedHashMap<>(2);
        applyDefault(environment, WEBFLUX_GLOBAL_CACHE, defaults);
        applyDefault(environment, LEGACY_GLOBAL_CACHE, defaults);
        if (defaults.isEmpty()) {
            log.info("Gateway security defaults: no keys injected (both LocalResponseCache flags already set); "
                    + "explicit config preserved");
            return;
        }
        environment.getPropertySources().addLast(new MapPropertySource(PROPERTY_SOURCE_NAME, defaults));
        log.info("Gateway security defaults: injected {} via property source '{}' — effect: global LocalResponseCache "
                        + "off unless app overrides (CVE-2026-59426). keys={}",
                defaults.size(), PROPERTY_SOURCE_NAME, defaults.keySet());
    }

    private static void applyDefault(ConfigurableEnvironment environment, String key, Map<String, Object> defaults) {
        String existing = environment.getProperty(key);
        if (existing == null) {
            defaults.put(key, "false");
            log.info("Gateway security defaults: key '{}' unset → set to false via '{}'", key, PROPERTY_SOURCE_NAME);
        }
        else {
            log.info("Gateway security defaults: key '{}' already set to '{}' → leave as-is", key, existing);
        }
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }
}
