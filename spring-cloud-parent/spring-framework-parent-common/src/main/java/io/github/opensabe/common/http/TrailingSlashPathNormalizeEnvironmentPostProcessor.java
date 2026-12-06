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

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.EnumerablePropertySource;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.PropertySource;

/**
 * CVE-2026-59414 workaround on Boot 3.x: strip trailing slashes from paths that feed
 * {@code EndpointRequest}/{@code PathRequest} matchers so double-slash patterns are not produced.
 */
public class TrailingSlashPathNormalizeEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    public static final String PROPERTY_SOURCE_NAME = "opensabeTrailingSlashPathNormalize";

    private static final String[] EXACT_KEYS = {
            "management.endpoints.web.base-path",
            "spring.h2.console.path"
    };

    private static final String PATH_MAPPING_PREFIX = "management.endpoints.web.path-mapping.";
    private static final String HEALTH_GROUP_PREFIX = "management.endpoint.health.group.";
    private static final String ADDITIONAL_PATH_SUFFIX = ".additional-path";

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        Map<String, Object> overrides = new LinkedHashMap<>();
        for (String key : EXACT_KEYS) {
            maybeNormalize(environment, key, overrides);
        }
        for (PropertySource<?> propertySource : environment.getPropertySources()) {
            if (!(propertySource instanceof EnumerablePropertySource<?> enumerable)) {
                continue;
            }
            for (String name : enumerable.getPropertyNames()) {
                if (name.startsWith(PATH_MAPPING_PREFIX)
                        || (name.startsWith(HEALTH_GROUP_PREFIX) && name.endsWith(ADDITIONAL_PATH_SUFFIX))) {
                    maybeNormalize(environment, name, overrides);
                }
            }
        }
        if (!overrides.isEmpty()) {
            environment.getPropertySources().addFirst(new MapPropertySource(PROPERTY_SOURCE_NAME, overrides));
        }
    }

    private static void maybeNormalize(ConfigurableEnvironment environment, String key,
            Map<String, Object> overrides) {
        if (overrides.containsKey(key)) {
            return;
        }
        String value = environment.getProperty(key);
        String normalized = stripTrailingSlash(value);
        if (normalized != null && !normalized.equals(value)) {
            overrides.put(key, normalized);
        }
    }

    static String stripTrailingSlash(String value) {
        if (value == null || value.length() <= 1 || !value.endsWith("/")) {
            return value;
        }
        int end = value.length();
        while (end > 1 && value.charAt(end - 1) == '/') {
            end--;
        }
        return value.substring(0, end);
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE - 10;
    }
}
