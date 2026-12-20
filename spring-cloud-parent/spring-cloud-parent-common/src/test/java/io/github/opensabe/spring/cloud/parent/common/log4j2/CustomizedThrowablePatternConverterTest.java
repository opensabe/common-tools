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
package io.github.opensabe.spring.cloud.parent.common.log4j2;

import org.apache.logging.log4j.Level;
import org.apache.logging.log4j.core.impl.Log4jLogEvent;
import org.apache.logging.log4j.core.impl.ThrowableProxy;
import org.apache.logging.log4j.message.SimpleMessage;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CustomizedThrowablePatternConverterTest {

    @Test
    void formatsThrowableViaCusExPlugin() {
        CustomizedThrowablePatternConverter converter =
                CustomizedThrowablePatternConverter.newInstance(null, null);
        RuntimeException boom = new RuntimeException("boom", new IllegalStateException("cause"));
        Log4jLogEvent event = Log4jLogEvent.newBuilder()
                .setLoggerName("test")
                .setLevel(Level.ERROR)
                .setMessage(new SimpleMessage("failed"))
                .setThrown(boom)
                .setThrownProxy(new ThrowableProxy(boom))
                .build();
        StringBuilder sb = new StringBuilder();
        converter.format(event, sb);
        assertThat(sb.toString()).contains("RuntimeException").contains("boom");
    }
}
