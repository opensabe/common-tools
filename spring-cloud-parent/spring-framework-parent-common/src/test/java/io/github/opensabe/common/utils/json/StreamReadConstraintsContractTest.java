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
package io.github.opensabe.common.utils.json;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.core.StreamReadConstraints;
import com.fasterxml.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Documents Jackson default {@link StreamReadConstraints} for consumers.
 * This repo does not customize limits; bumping jackson-bom must not silently tighten further
 * without updating these assertions and the CVE hardening doc.
 */
class StreamReadConstraintsContractTest {

    @Test
    void jsonUtilUsesDocumentedDefaultConstraints() {
        ObjectMapper mapper = JsonUtil.mapper();
        StreamReadConstraints constraints = mapper.getFactory().streamReadConstraints();
        assertThat(constraints.getMaxStringLength()).isEqualTo(StreamReadConstraints.DEFAULT_MAX_STRING_LEN);
        assertThat(constraints.getMaxNumberLength()).isEqualTo(StreamReadConstraints.DEFAULT_MAX_NUM_LEN);
        assertThat(constraints.getMaxNestingDepth()).isEqualTo(StreamReadConstraints.DEFAULT_MAX_DEPTH);
    }

    @Test
    void parsesNearDefaultStringLimitAndRejectsOver() throws Exception {
        ObjectMapper mapper = JsonUtil.mapper();
        int max = mapper.getFactory().streamReadConstraints().getMaxStringLength();
        String ok = "\"" + "a".repeat(Math.min(max, 10_000)) + "\"";
        assertThatCode(() -> mapper.readTree(ok)).doesNotThrowAnyException();

        if (max < Integer.MAX_VALUE - 16) {
            String tooBig = "\"" + "a".repeat(max + 1) + "\"";
            assertThatThrownBy(() -> mapper.readTree(tooBig)).isInstanceOf(Exception.class);
        }
    }
}
