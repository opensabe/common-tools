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

    private static final String PATH_MAPPING_COMPACT_PREFIX = compact(PATH_MAPPING_PREFIX);
    private static final String HEALTH_GROUP_COMPACT_PREFIX = compact(HEALTH_GROUP_PREFIX);
    private static final String ADDITIONAL_PATH_COMPACT_SUFFIX = compact(ADDITIONAL_PATH_SUFFIX);

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        Map<String, Object> overrides = new LinkedHashMap<>();
        for (String key : EXACT_KEYS) {
            maybeNormalize(environment, key, null, overrides);
        }
        for (PropertySource<?> propertySource : environment.getPropertySources()) {
            if (!(propertySource instanceof EnumerablePropertySource<?> enumerable)) {
                continue;
            }
            for (String name : enumerable.getPropertyNames()) {
                String canonical = resolveCanonicalKey(name);
                if (canonical != null) {
                    maybeNormalize(environment, canonical, name, overrides);
                }
            }
        }
        if (!overrides.isEmpty()) {
            environment.getPropertySources().addFirst(new MapPropertySource(PROPERTY_SOURCE_NAME, overrides));
        }
    }

    /**
     * Map a raw property name (dotted YAML key or env-style {@code MANAGEMENT_...}) to the
     * canonical dotted key used for overrides, or {@code null} if unrelated.
     */
    static String resolveCanonicalKey(String name) {
        if (name == null || name.isEmpty()) {
            return null;
        }
        if (name.startsWith(PATH_MAPPING_PREFIX)) {
            return name;
        }
        if (name.startsWith(HEALTH_GROUP_PREFIX) && name.endsWith(ADDITIONAL_PATH_SUFFIX)) {
            return name;
        }
        String compacted = compact(name);
        if (compacted.startsWith(PATH_MAPPING_COMPACT_PREFIX)
                && compacted.length() > PATH_MAPPING_COMPACT_PREFIX.length()) {
            return PATH_MAPPING_PREFIX + compacted.substring(PATH_MAPPING_COMPACT_PREFIX.length());
        }
        if (compacted.startsWith(HEALTH_GROUP_COMPACT_PREFIX)
                && compacted.endsWith(ADDITIONAL_PATH_COMPACT_SUFFIX)
                && compacted.length() > HEALTH_GROUP_COMPACT_PREFIX.length() + ADDITIONAL_PATH_COMPACT_SUFFIX.length()) {
            String group = compacted.substring(
                    HEALTH_GROUP_COMPACT_PREFIX.length(),
                    compacted.length() - ADDITIONAL_PATH_COMPACT_SUFFIX.length());
            return HEALTH_GROUP_PREFIX + group + ADDITIONAL_PATH_SUFFIX;
        }
        return null;
    }

    private static String compact(String name) {
        StringBuilder sb = new StringBuilder(name.length());
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (c == '.' || c == '-' || c == '_') {
                continue;
            }
            sb.append(Character.toLowerCase(c));
        }
        return sb.toString();
    }

    private static void maybeNormalize(ConfigurableEnvironment environment, String key,
            String fallbackKey, Map<String, Object> overrides) {
        if (overrides.containsKey(key)) {
            return;
        }
        String value = environment.getProperty(key);
        if (value == null && fallbackKey != null && !fallbackKey.equals(key)) {
            value = environment.getProperty(fallbackKey);
        }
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
