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

import java.util.Set;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Tag;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;

import static org.assertj.core.api.Assertions.assertThat;

class AlarmMetricsTest {

    private SimpleMeterRegistry registry;

    @BeforeEach
    void setUp() {
        registry = new SimpleMeterRegistry();
        AlarmMetrics.setMeterRegistry(registry);
        AlarmUtil.CLUSTER = "";
        AlarmUtil.setKeywordTagMode(AlarmUtil.KeywordTagMode.DISABLED);
    }

    @AfterEach
    void tearDown() {
        AlarmMetrics.clearMeterRegistry();
        AlarmUtil.CLUSTER = "";
        AlarmUtil.setKeywordTagMode(AlarmUtil.KeywordTagMode.DISABLED);
    }

    @Test
    void normalizeKeywordUsesPrefixBeforeColon() {
        assertThat(AlarmMetrics.normalizeKeyword("CommonLogFilter-getQueryParams: found {}"))
                .isEqualTo("commonlogfilter-getqueryparams");
        assertThat(AlarmMetrics.normalizeKeyword("no-colon message")).isEqualTo("no-colonmessage");
        assertThat(AlarmMetrics.normalizeKeyword("")).isEqualTo(AlarmMetrics.KEYWORD_UNKNOWN);
        assertThat(AlarmMetrics.normalizeKeyword(null)).isEqualTo(AlarmMetrics.KEYWORD_UNKNOWN);
        assertThat(AlarmMetrics.normalizeKeyword(":::")).isEqualTo(AlarmMetrics.KEYWORD_UNKNOWN);
    }

    @Test
    void normalizeKeywordTruncatesToMaxLength() {
        String longPrefix = "a".repeat(80) + ": rest";
        assertThat(AlarmMetrics.normalizeKeyword(longPrefix)).hasSize(64);
    }

    @Test
    void resolveKeywordDefaultsToNaAndOptInUsesTemplate() {
        assertThat(AlarmMetrics.resolveKeyword("DemoService-check: boom")).isEqualTo(AlarmMetrics.KEYWORD_DISABLED);
        AlarmUtil.setKeywordTagMode(AlarmUtil.KeywordTagMode.TEMPLATE);
        assertThat(AlarmMetrics.resolveKeyword("DemoService-check: boom")).isEqualTo("demoservice-check");
        String longPrefix = "a".repeat(80) + ": rest";
        assertThat(AlarmMetrics.resolveKeyword(longPrefix)).hasSize(64);
    }

    @Test
    void normalizeGroupsStripsClusterAndDefaultsToNone() {
        AlarmUtil.CLUSTER = "-prod";
        assertThat(AlarmMetrics.normalizeGroups(Set.of("rd-prod", "op-prod")))
                .containsExactlyInAnyOrder("rd", "op");
        assertThat(AlarmMetrics.normalizeGroups(Set.of())).containsExactly(AlarmMetrics.GROUP_NONE);
        assertThat(AlarmMetrics.normalizeGroups(null)).containsExactly(AlarmMetrics.GROUP_NONE);
    }

    @Test
    void normalizeGroupsBoundsClientControlledValues() {
        assertThat(AlarmMetrics.normalizeGroups(Set.of("rd-000001", "zzz-client")))
                .containsExactlyInAnyOrder("rd", AlarmMetrics.GROUP_OTHER);
        assertThat(AlarmMetrics.boundGroupTag("project1pm")).isEqualTo("pm");
        assertThat(AlarmMetrics.boundGroupTag("rd")).isEqualTo("rd");
        assertThat(AlarmMetrics.boundGroupTag("zzz-client")).isEqualTo(AlarmMetrics.GROUP_OTHER);
    }

    @Test
    void boundGroupTagRejectsAlphabeticFalsePositives() {
        assertThat(AlarmMetrics.boundGroupTag("imageupload")).isEqualTo(AlarmMetrics.GROUP_OTHER);
        assertThat(AlarmMetrics.boundGroupTag("award")).isEqualTo(AlarmMetrics.GROUP_OTHER);
        assertThat(AlarmMetrics.boundGroupTag("upload")).isEqualTo(AlarmMetrics.GROUP_OTHER);
        assertThat(AlarmMetrics.boundGroupTag("failed")).isEqualTo(AlarmMetrics.GROUP_OTHER);
    }

    @Test
    void boundGroupTagRejectsDigitPlusEnglishSuffixTitles() {
        assertThat(AlarmMetrics.boundGroupTag("alarm-v3 multiple bets one award"))
                .isEqualTo(AlarmMetrics.GROUP_OTHER);
        assertThat(AlarmMetrics.boundGroupTag("alarm-hub_88 promo round award"))
                .isEqualTo(AlarmMetrics.GROUP_OTHER);
        assertThat(AlarmMetrics.boundGroupTag("alarm-v3-award")).isEqualTo(AlarmMetrics.GROUP_OTHER);
        assertThat(AlarmMetrics.boundGroupTag("hub88award")).isEqualTo(AlarmMetrics.GROUP_OTHER);
    }

    @Test
    void fatalIncrementsPerGroupWithDisabledKeyword() {
        AlarmUtil.fatal("DemoService-check: boom {}", Set.of("rd", "op"), true, "x");

        assertThat(counter("rd", "fatal", "true", AlarmMetrics.KEYWORD_DISABLED).count()).isEqualTo(1.0);
        assertThat(counter("op", "fatal", "true", AlarmMetrics.KEYWORD_DISABLED).count()).isEqualTo(1.0);
        assertThat(findCounter("none", "fatal", "true", AlarmMetrics.KEYWORD_DISABLED)).isNull();
    }

    @Test
    void fatalWithTemplateKeywordMode() {
        AlarmUtil.setKeywordTagMode(AlarmUtil.KeywordTagMode.TEMPLATE);
        AlarmUtil.fatal("DemoService-check: boom {}", Set.of("rd"), true, "x");
        assertThat(counter("rd", "fatal", "true", "demoservice-check").count()).isEqualTo(1.0);
    }

    @Test
    void fatalWithoutGroupsUsesNone() {
        AlarmUtil.fatal("PlainAlarm without brackets");

        assertThat(counter("none", "fatal", "false", AlarmMetrics.KEYWORD_DISABLED).count()).isEqualTo(1.0);
    }

    @Test
    void imageUploadBracketDoesNotMapToAd() {
        AlarmUtil.fatal("[ImageUpload] boom");
        assertThat(counter("none", "fatal", "false", AlarmMetrics.KEYWORD_DISABLED).count()).isEqualTo(1.0);
        assertThat(findCounter("ad", "fatal", "false", AlarmMetrics.KEYWORD_DISABLED)).isNull();
    }

    @Test
    void accumulatedUsesAccumulatedType() {
        AlarmUtil.errorAccumulatedFatal(0, 1, TimeUnit.MINUTES, "ThrottleSvc-run: overflow");

        assertThat(counter("none", "accumulated", "false", AlarmMetrics.KEYWORD_DISABLED).count()).isEqualTo(1.0);
        assertThat(findCounter("none", "fatal", "false", AlarmMetrics.KEYWORD_DISABLED)).isNull();
    }

    private Counter counter(String group, String type, String unique, String keyword) {
        Counter c = findCounter(group, type, unique, keyword);
        assertThat(c).as("counter %s/%s/%s/%s", group, type, unique, keyword).isNotNull();
        return c;
    }

    private Counter findCounter(String group, String type, String unique, String keyword) {
        return registry.find(AlarmMetrics.METRIC_NAME)
                .tags(TAGS(group, type, unique, keyword))
                .counter();
    }

    private static Iterable<Tag> TAGS(String group, String type, String unique, String keyword) {
        return java.util.List.of(
                Tag.of(AlarmMetrics.TAG_GROUP, group),
                Tag.of(AlarmMetrics.TAG_TYPE, type),
                Tag.of(AlarmMetrics.TAG_UNIQUE, unique),
                Tag.of(AlarmMetrics.TAG_KEYWORD, keyword)
        );
    }
}
