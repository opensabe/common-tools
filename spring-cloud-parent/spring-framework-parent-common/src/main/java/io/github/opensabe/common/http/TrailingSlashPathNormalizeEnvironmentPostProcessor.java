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
import java.util.stream.Collectors;

import org.apache.commons.logging.Log;
import org.apache.commons.logging.LogFactory;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.boot.logging.DeferredLogFactory;
import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.EnumerablePropertySource;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.PropertySource;

/**
 * CVE-2026-59414 workaround on Boot 3.x: strip trailing slashes from paths that feed
 * {@code EndpointRequest}/{@code PathRequest} matchers so double-slash patterns are not produced.
 * <p>
 * Runs twice: early as {@link EnvironmentPostProcessor} on literal values only (no placeholder
 * resolution, so disabled H2 / unresolved tokens cannot abort startup), then again as
 * {@link ApplicationContextInitializer} after bootstrap {@code PropertySourceLocator} values are
 * present so placeholders can be normalized too.
 */
public class TrailingSlashPathNormalizeEnvironmentPostProcessor
        implements EnvironmentPostProcessor, ApplicationContextInitializer<ConfigurableApplicationContext>, Ordered {

    public static final String PROPERTY_SOURCE_NAME = "opensabeTrailingSlashPathNormalize";

    private static final String H2_CONSOLE_ENABLED = "spring.h2.console.enabled";
    private static final String H2_CONSOLE_PATH = "spring.h2.console.path";

    private static final String[] EXACT_KEYS = {
            "management.endpoints.web.base-path",
            H2_CONSOLE_PATH
    };

    private static final String PATH_MAPPING_PREFIX = "management.endpoints.web.path-mapping.";
    private static final String HEALTH_GROUP_PREFIX = "management.endpoint.health.group.";
    private static final String ADDITIONAL_PATH_SUFFIX = ".additional-path";

    private static final String PATH_MAPPING_COMPACT_PREFIX = compact(PATH_MAPPING_PREFIX);
    private static final String HEALTH_GROUP_COMPACT_PREFIX = compact(HEALTH_GROUP_PREFIX);
    private static final String ADDITIONAL_PATH_COMPACT_SUFFIX = compact(ADDITIONAL_PATH_SUFFIX);

    private final Log log;

    public TrailingSlashPathNormalizeEnvironmentPostProcessor() {
        this.log = LogFactory.getLog(getClass());
    }

    public TrailingSlashPathNormalizeEnvironmentPostProcessor(DeferredLogFactory logFactory) {
        this.log = logFactory.getLog(getClass());
    }

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        normalize(environment, false);
    }

    @Override
    public void initialize(ConfigurableApplicationContext applicationContext) {
        normalize(applicationContext.getEnvironment(), true);
    }

    void normalize(ConfigurableEnvironment environment, boolean resolvePlaceholders) {
        // Drop our previous override source before reading so a later pass (initializer)
        // rebuilds from underlying values instead of seeing already-normalized overlays.
        if (environment.getPropertySources().contains(PROPERTY_SOURCE_NAME)) {
            environment.getPropertySources().remove(PROPERTY_SOURCE_NAME);
        }
        Map<String, Object> overrides = new LinkedHashMap<>();
        Map<String, String> beforeByKey = new LinkedHashMap<>();
        for (String key : EXACT_KEYS) {
            if (H2_CONSOLE_PATH.equals(key) && !isH2ConsoleEnabled(environment, resolvePlaceholders)) {
                continue;
            }
            maybeNormalize(environment, key, null, overrides, beforeByKey, resolvePlaceholders);
        }
        for (PropertySource<?> propertySource : environment.getPropertySources()) {
            if (!(propertySource instanceof EnumerablePropertySource<?> enumerable)) {
                continue;
            }
            for (String name : enumerable.getPropertyNames()) {
                String canonical = resolveCanonicalKey(name);
                if (canonical != null) {
                    maybeNormalize(environment, canonical, name, overrides, beforeByKey, resolvePlaceholders);
                }
            }
        }
        if (overrides.isEmpty()) {
            return;
        }
        environment.getPropertySources().addFirst(new MapPropertySource(PROPERTY_SOURCE_NAME, overrides));
        String pass = resolvePlaceholders ? "initializer" : "epp";
        String changes = beforeByKey.entrySet().stream()
                .map(e -> e.getKey() + ": '" + e.getValue() + "' → '" + overrides.get(e.getKey()) + "'")
                .collect(Collectors.joining(", "));
        log.info("Trailing-slash normalize [" + pass + "]: " + overrides.size()
                + " key(s) via '" + PROPERTY_SOURCE_NAME
                + "' — effect: avoid double-slash EndpointRequest/PathRequest patterns (CVE-2026-59414). "
                + changes);
    }

    private static boolean isH2ConsoleEnabled(ConfigurableEnvironment environment, boolean resolvePlaceholders) {
        String value = readValue(environment, H2_CONSOLE_ENABLED, null, resolvePlaceholders);
        if (value == null) {
            return false;
        }
        return Boolean.parseBoolean(value.trim());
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
            String fallbackKey, Map<String, Object> overrides, Map<String, String> beforeByKey,
            boolean resolvePlaceholders) {
        if (overrides.containsKey(key)) {
            return;
        }
        String value = readValue(environment, key, fallbackKey, resolvePlaceholders);
        String normalized = stripTrailingSlash(value);
        if (normalized != null && !normalized.equals(value)) {
            beforeByKey.put(key, value);
            overrides.put(key, normalized);
        }
    }

    private static String readValue(ConfigurableEnvironment environment, String key, String fallbackKey,
            boolean resolvePlaceholders) {
        if (resolvePlaceholders) {
            try {
                String value = environment.getProperty(key);
                if (value == null && fallbackKey != null && !fallbackKey.equals(key)) {
                    value = environment.getProperty(fallbackKey);
                }
                return value;
            }
            catch (IllegalArgumentException ex) {
                // Unresolved nested placeholder — leave for a later pass or skip.
                return null;
            }
        }
        String value = findRawValue(environment, key);
        if (value == null && fallbackKey != null && !fallbackKey.equals(key)) {
            value = findRawValue(environment, fallbackKey);
        }
        if (value != null && value.contains("${")) {
            return null;
        }
        return value;
    }

    private static String findRawValue(ConfigurableEnvironment environment, String key) {
        for (PropertySource<?> propertySource : environment.getPropertySources()) {
            Object raw = propertySource.getProperty(key);
            if (raw != null) {
                return String.valueOf(raw);
            }
        }
        return null;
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
