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

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.fasterxml.jackson.annotation.JsonIgnore;
import org.apache.logging.log4j.message.Message;
import org.apache.logging.log4j.message.MessageFactory;

import com.github.benmanes.caffeine.cache.Caffeine;
import com.github.benmanes.caffeine.cache.LoadingCache;

import io.github.opensabe.common.observation.UnifiedObservationFactory;
import io.github.opensabe.common.utils.json.JsonUtil;
import io.micrometer.observation.Observation;
import io.micrometer.tracing.TraceContext;
import it.unimi.dsi.fastutil.Pair;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import lombok.extern.log4j.Log4j2;

/**
 * 目前 ops 报警，针对 app.log 仅收集 error 级别，聚合统计个数报警到 rd
 * 针对 app.alarm.log 收集所有 json，根据 unique 判断是否聚合，报警到对应报警组
 * 我们的目标是：
 * 1. 以后去掉 fatal 级别，第一步是先将 fatal 集中起来以后一起改，目前全部集中到了 AlarmLog.log.fatal，其实现在就能去掉，级别也没有打印出
 * 2. app.log 中聚合 error 的逻辑，放在后台自己控制，同时针对不同报警设置不同的限制
 * 3. 原有的 fatal 输出到 app.alarm.log, 并且格式是 json，便于 ops 解析
 */
@Log4j2
public class AlarmUtil {

    /**
     * Optional cluster suffix appended to exact alarm-group tokens written to alarm.log
     * (via {@link #extractGroup(String)} and {@link Group#add(String)}).
     * Default {@code ""} is a no-op. Non-empty values (e.g. {@code "-prod"}) change the literal
     * group strings in logs; {@link AlarmMetrics} strips this suffix before bounding metric tags.
     * Set at application bootstrap if needed.
     */
    public static String CLUSTER = "";

    /**
     * Controls Prometheus {@code keyword} tag cardinality for {@code opensabe_alarm_total}.
     * Default {@link KeywordTagMode#DISABLED} keeps the tag key but uses a fixed low-cardinality
     * value; {@link KeywordTagMode#TEMPLATE} restores template-prefix keywords (higher cardinality).
     */
    public enum KeywordTagMode {
        DISABLED,
        TEMPLATE
    }

    /**
     * @see KeywordTagMode
     */
    public static void setKeywordTagMode(KeywordTagMode mode) {
        AlarmMetrics.setKeywordTagMode(mode);
    }

    /**
     * @see KeywordTagMode
     */
    public static KeywordTagMode getKeywordTagMode() {
        return AlarmMetrics.getKeywordTagMode();
    }

    //实现一个近似于固定窗口（非滑动窗口）的报警，即报警第一次出现之后 Interval 时间内如果超过多少次就会报警，报警后清空
    private static final LoadingCache<Interval, LoadingCache<String, AtomicInteger>> ERROR_CACHE =
            Caffeine.newBuilder().build(k -> {
                return Caffeine.newBuilder().expireAfterWrite(k.interval, k.timeUnit)
                        .build(s -> new AtomicInteger(0));
            });
    private static final Pattern UNIQUE_PATTERN = Pattern.compile("\\bUNIQUE\\b", Pattern.CASE_INSENSITIVE);
    /**
     * Alarm group whitelist (preset + externally registered). Also used to bound Prometheus
     * {@code group} tag cardinality. Preset groups are seeded at class load; callers may only
     * append via {@link #registerGroup(String)} / {@link #registerGroups(String...)}.
     */
    static final Set<String> ALL_GROUPS = ConcurrentHashMap.newKeySet();

    static {
        ALL_GROUPS.addAll(Set.of(
                "pm", "op", "mk", "rd", "td", "ad", "pr", "fm", "qa", "cs", "frt", "and", "ios"
        ));
    }

    private static final Pattern EXTRACT_GROUP_PATTERN = Pattern.compile("\\[(.*?)\\]");

    /**
     * Register an additional alarm group. Idempotent; preset groups cannot be removed.
     *
     * @param group group name (will be trimmed and lower-cased)
     * @throws IllegalArgumentException if blank or contains ',', '[', or ']'
     */
    public static void registerGroup(String group) {
        ALL_GROUPS.add(normalizeAndValidateGroup(group));
    }

    /**
     * Register multiple additional alarm groups. Idempotent.
     *
     * @param groups group names
     * @throws IllegalArgumentException if any name is invalid
     */
    public static void registerGroups(String... groups) {
        if (groups == null) {
            throw new IllegalArgumentException("groups must not be null");
        }
        for (String group : groups) {
            registerGroup(group);
        }
    }

    /**
     * Unmodifiable view of all registered alarm groups (preset + externally registered).
     */
    public static Set<String> getAllGroups() {
        return Collections.unmodifiableSet(ALL_GROUPS);
    }

    private static String normalizeAndValidateGroup(String group) {
        if (group == null || group.isBlank()) {
            throw new IllegalArgumentException("group must not be null or blank");
        }
        String normalized = group.trim().toLowerCase(Locale.ROOT);
        if (normalized.isEmpty()) {
            throw new IllegalArgumentException("group must not be blank");
        }
        if (normalized.indexOf(',') >= 0 || normalized.indexOf('[') >= 0 || normalized.indexOf(']') >= 0) {
            throw new IllegalArgumentException("group must not contain ',', '[' or ']': " + group);
        }
        return normalized;
    }

    /**
     * 默认 5 分钟内超过 5 次就会报警
     *
     * @param message
     * @param params
     */
    public static void errorAccumulatedFatal(String message, Object... params) {
        errorAccumulatedFatal(5, 5, TimeUnit.MINUTES, message, params);
    }

    public static void errorAccumulatedFatal(int threshold, long interval, TimeUnit timeUnit, String message, Object... params) {
        LoadingCache<String, AtomicInteger> cache = ERROR_CACHE.get(Interval.builder().interval(interval).timeUnit(timeUnit).build());
        AtomicInteger atomicInteger = cache.get(message);
        int count = atomicInteger.incrementAndGet();
        if (count > threshold) {
            atomicInteger.set(0);
            log.warn("AlarmUtil-errorAccumulatedFatal: Threshold {}[{}{}] reached, therefore output as fatal", threshold, interval, timeUnit);
            fatalInternal(AlarmMetrics.TYPE_ACCUMULATED,
                    "[AlarmThreshold: {} times in {} {}]" + message, null, null, threshold, interval, timeUnit, params);
        } else {
            log.warn("[AlarmUtil-errorAccumulatedFatal: Threshold {}[{}{}] not reached, therefore output as warn not as fatal or error]" + message, threshold, interval, timeUnit, params);
        }
    }

    public static void fatal(String message, Object... params) {
        fatalInternal(AlarmMetrics.TYPE_FATAL, message, null, null, params);
    }

    private static Pair<String, String> analysisTraceSpan() {
        try {
            UnifiedObservationFactory unifiedObservationFactory = SpringUtil.getBean(UnifiedObservationFactory.class);
            if (Objects.nonNull(unifiedObservationFactory)) {
                Observation currentObservation = unifiedObservationFactory.getCurrentObservation();
                if (Objects.nonNull(currentObservation)) {
                    TraceContext traceContext = UnifiedObservationFactory.getTraceContext(currentObservation);
                    return Pair.of(traceContext.traceId(), traceContext.spanId());
                }
            }
        } catch (Throwable throwable) {

        }

        return Pair.of("", "");
    }

    public static void fatal(String message, Set<String> groups, Boolean unique, Object... params) {
        fatalInternal(AlarmMetrics.TYPE_FATAL, message, groups, unique, params);
    }

    private static void fatalInternal(String type, String message, Set<String> groups, Boolean unique, Object... params) {
        final boolean explicit = groups != null;
        final String logMessage = explicit
                ? groups.toString() + " " + (Boolean.TRUE.equals(unique) ? "UNIQUE " : "") + message
                : message;
        log.fatal(logMessage, params);
        Pair<String, String> traceSpan = analysisTraceSpan();
        MessageFactory messageFactory = AlarmLog.log.getMessageFactory();
        Message messageAlarmLog = messageFactory.newMessage(message, params);
        String formattedMessage = messageAlarmLog.getFormattedMessage();
        Boolean uniqueValue = explicit ? unique : hasUnique(formattedMessage);
        Set<String> groupValue = explicit ? groups : extractGroup(formattedMessage);
        AlarmLogContent alarmLogContent = AlarmLogContent
                .builder()
                .unique(uniqueValue)
                .group(groupValue)
                .content(formattedMessage)
                .traceId(traceSpan.left())
                .spanId(traceSpan.right())
                .template(message)
                .build();
        AlarmLog.log.fatal(JsonUtil.toJSONString(alarmLogContent));
        AlarmMetrics.record(type, groupValue, uniqueValue, message);
    }

    public static class Group extends HashSet<String> {

        @JsonIgnore
        private final String cluster;

        private Group(String cluster) {
            this.cluster = cluster;
        }

        public static Group builder (String cluster) {
            return new Group(cluster);
        }
        public static Group builder () {
            return new Group(CLUSTER);
        }


        @Override
        public boolean add(String string) {
            return super.add(string+CLUSTER);
        }

        public Group pm() {
            add("pm");
            return this;
        }

        public Group op() {
            add("op");
            return this;
        }

        public Group mk() {
            add("mk");
            return this;
        }
        public Group rd() {
            add("rd");
            return this;
        }

        public Group td() {
            add("td");
            return this;
        }

        public Group ad() {
            add("ad");
            return this;
        }

        public Group pr() {
            add("pr");
            return this;
        }




    }

    public static Boolean hasUnique(String searchString) {
        // 创建 Matcher 对象
        Matcher matcher = UNIQUE_PATTERN.matcher(searchString);
        // 进行匹配
        if (matcher.find()) {
            return Boolean.TRUE;
        } else {
            return Boolean.FALSE;
        }
    }

    public static Set<String> extractGroup(String searchString) {
        Matcher matcher = EXTRACT_GROUP_PATTERN.matcher(searchString);
        Set<String> values = new HashSet<>();

        while (matcher.find()) {
            boolean find = false;
            String content = matcher.group(1);
            for (String part : content.split(",")) {
                String s = AlarmGroupMatch.normalizeToken(part);
                if (s.isEmpty()) {
                    continue;
                }
                if (ALL_GROUPS.contains(s)) {
                    find = true;
                    values.add(s + CLUSTER);
                } else if (AlarmGroupMatch.allowsFuzzy(s)
                        && AlarmGroupMatch.firstFuzzyKnown(s, ALL_GROUPS) != null) {
                    // Digit-gated fuzzy (e.g. project1pm); keep raw token for ops log parsing.
                    find = true;
                    values.add(s);
                }
            }
            if (find) {
                break;
            }
        }
        return values;
    }

    @Log4j2
    public static class AlarmLog {

    }

    @Log4j2
    public static class AlarmTraceLog {

    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class AlarmLogContent {
        private Boolean unique;

        private Set<String> group;

        private String content;

        private String template;

        private String traceId;

        private String spanId;

        @Builder.Default
        private LocalDateTime localDateTime = LocalDateTime.now();
    }

    @Data
    @Builder
    @AllArgsConstructor
    private static final class Interval {
        private final long interval;
        private final TimeUnit timeUnit;
    }

}
