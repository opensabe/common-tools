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

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.boot.logging.DeferredLogFactory;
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

    private final Log log;

    public GatewaySecurityDefaultsEnvironmentPostProcessor() {
        this.log = LogFactory.getLog(getClass());
    }

    public GatewaySecurityDefaultsEnvironmentPostProcessor(DeferredLogFactory logFactory) {
        this.log = logFactory.getLog(getClass());
    }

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
        log.info("Gateway security defaults: injected " + defaults.size()
                + " via property source '" + PROPERTY_SOURCE_NAME
                + "' — effect: global LocalResponseCache off unless app overrides (CVE-2026-59426). keys="
                + defaults.keySet());
    }

    private void applyDefault(ConfigurableEnvironment environment, String key, Map<String, Object> defaults) {
        String existing = environment.getProperty(key);
        if (existing == null) {
            defaults.put(key, "false");
            log.info("Gateway security defaults: key '" + key + "' unset → set to false via '"
                    + PROPERTY_SOURCE_NAME + "'");
        }
        else {
            log.info("Gateway security defaults: key '" + key + "' already set to '" + existing
                    + "' → leave as-is");
        }
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }
}
