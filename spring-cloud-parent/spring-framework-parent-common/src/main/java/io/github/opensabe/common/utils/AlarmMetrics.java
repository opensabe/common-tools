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
package io.github.opensabe.common.utils;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;

/**
 * Low-cardinality Prometheus counters for {@link AlarmUtil} emissions.
 *
 * <p>By default the {@code keyword} tag is fixed to {@link #KEYWORD_DISABLED} so template text
 * does not explode series cardinality. Call {@link AlarmUtil#setKeywordTagMode} with
 * {@link AlarmUtil.KeywordTagMode#TEMPLATE} to opt into template-prefix keywords.
 */
final class AlarmMetrics {

    static final String METRIC_NAME = "opensabe_alarm_total";
    static final String TAG_GROUP = "group";
    static final String TAG_TYPE = "type";
    static final String TAG_UNIQUE = "unique";
    static final String TAG_KEYWORD = "keyword";

    static final String TYPE_FATAL = "fatal";
    static final String TYPE_ACCUMULATED = "accumulated";
    static final String GROUP_NONE = "none";
    static final String GROUP_OTHER = "other";
    static final String KEYWORD_UNKNOWN = "unknown";
    /** Fixed low-cardinality value when keyword tagging is {@link AlarmUtil.KeywordTagMode#DISABLED}. */
    static final String KEYWORD_DISABLED = "na";

    private static final int KEYWORD_MAX_LEN = 64;

    private static volatile MeterRegistry meterRegistryOverride;
    private static volatile AlarmUtil.KeywordTagMode keywordTagMode = AlarmUtil.KeywordTagMode.DISABLED;

    private AlarmMetrics() {
    }

    static void setMeterRegistry(MeterRegistry registry) {
        meterRegistryOverride = registry;
    }

    static void clearMeterRegistry() {
        meterRegistryOverride = null;
    }

    static void setKeywordTagMode(AlarmUtil.KeywordTagMode mode) {
        keywordTagMode = mode == null ? AlarmUtil.KeywordTagMode.DISABLED : mode;
    }

    static AlarmUtil.KeywordTagMode getKeywordTagMode() {
        return keywordTagMode;
    }

    static void record(String type, Set<String> groups, Boolean unique, String template) {
        try {
            MeterRegistry registry = resolveRegistry();
            if (registry == null) {
                return;
            }
            String keyword = resolveKeyword(template);
            String uniqueValue = Boolean.TRUE.equals(unique) ? "true" : "false";
            String safeType = TYPE_ACCUMULATED.equals(type) ? TYPE_ACCUMULATED : TYPE_FATAL;
            for (String group : normalizeGroups(groups)) {
                Counter.builder(METRIC_NAME)
                        .tag(TAG_GROUP, group)
                        .tag(TAG_TYPE, safeType)
                        .tag(TAG_UNIQUE, uniqueValue)
                        .tag(TAG_KEYWORD, keyword)
                        .register(registry)
                        .increment();
            }
        }
        catch (Throwable ignored) {
            // Never interfere with alarm emission.
        }
    }

    static String resolveKeyword(String template) {
        if (keywordTagMode != AlarmUtil.KeywordTagMode.TEMPLATE) {
            return KEYWORD_DISABLED;
        }
        return normalizeKeyword(template);
    }

    static Set<String> normalizeGroups(Set<String> groups) {
        if (groups == null || groups.isEmpty()) {
            return Set.of(GROUP_NONE);
        }
        String cluster = AlarmUtil.CLUSTER == null ? "" : AlarmUtil.CLUSTER;
        String clusterSuffix = cluster.toLowerCase(Locale.ROOT);
        Set<String> normalized = new LinkedHashSet<>();
        for (String raw : groups) {
            if (raw == null || raw.isBlank()) {
                continue;
            }
            String group = AlarmGroupMatch.normalizeToken(raw);
            if (!clusterSuffix.isEmpty() && group.endsWith(clusterSuffix)) {
                group = group.substring(0, group.length() - clusterSuffix.length());
            }
            if (group.isEmpty()) {
                continue;
            }
            normalized.add(boundGroupTag(group));
        }
        return normalized.isEmpty() ? Set.of(GROUP_NONE) : Collections.unmodifiableSet(normalized);
    }

    /**
     * Bound metric {@code group} tags to {@link AlarmUtil#ALL_GROUPS} (or a single known base
     * match). Client-influenced values such as {@code rd-000001} collapse to {@code rd}/{@code other}.
     * Fuzzy prefix/suffix matching is digit-gated (same rule as {@link AlarmUtil#extractGroup}).
     * When multiple known groups match, prefer the longest match and then {@code endsWith}.
     */
    static String boundGroupTag(String group) {
        if (AlarmUtil.ALL_GROUPS.contains(group)) {
            return group;
        }
        if (!AlarmGroupMatch.allowsFuzzy(group)) {
            return GROUP_OTHER;
        }
        String best = AlarmGroupMatch.bestFuzzyKnown(group, AlarmUtil.ALL_GROUPS);
        return best == null ? GROUP_OTHER : best;
    }

    static String normalizeKeyword(String template) {
        if (template == null || template.isBlank()) {
            return KEYWORD_UNKNOWN;
        }
        String prefix = template;
        int colon = template.indexOf(':');
        if (colon >= 0) {
            prefix = template.substring(0, colon);
        }
        StringBuilder sb = new StringBuilder(Math.min(prefix.length(), KEYWORD_MAX_LEN));
        for (int i = 0; i < prefix.length() && sb.length() < KEYWORD_MAX_LEN; i++) {
            char c = prefix.charAt(i);
            if (c == '{' || c == '}') {
                continue;
            }
            if ((c >= 'a' && c <= 'z')
                    || (c >= 'A' && c <= 'Z')
                    || (c >= '0' && c <= '9')
                    || c == '.' || c == '_' || c == '-') {
                sb.append(Character.toLowerCase(c));
            }
        }
        return sb.length() == 0 ? KEYWORD_UNKNOWN : sb.toString();
    }

    private static MeterRegistry resolveRegistry() {
        if (meterRegistryOverride != null) {
            return meterRegistryOverride;
        }
        try {
            if (SpringUtil.getApplicationContext() == null) {
                return null;
            }
            return SpringUtil.getBean(MeterRegistry.class);
        }
        catch (Throwable ignored) {
            return null;
        }
    }
}
