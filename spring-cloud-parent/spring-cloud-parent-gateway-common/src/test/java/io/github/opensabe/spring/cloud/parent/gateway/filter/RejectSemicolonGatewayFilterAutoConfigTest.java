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
package io.github.opensabe.spring.cloud.parent.gateway.filter;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

import static org.assertj.core.api.Assertions.assertThat;

class RejectSemicolonGatewayFilterAutoConfigTest {

    private final ReactiveWebApplicationContextRunner runner = new ReactiveWebApplicationContextRunner()
            .withUserConfiguration(RejectSemicolonOnlyConfiguration.class);

    @Test
    void registersByDefaultWithOrderAfterTraceId() {
        runner.run(context -> {
            assertThat(context).hasSingleBean(RejectSemicolonGatewayFilter.class);
            assertThat(context.getBean(RejectSemicolonGatewayFilter.class).getOrder())
                    .isEqualTo(RejectSemicolonGatewayFilter.ORDER)
                    .isEqualTo(TraceIdFilter.ORDER + 1);
        });
    }

    @Test
    void disabledWhenPropertyFalse() {
        runner.withPropertyValues("opensabe.http.reject-semicolon.enabled=false")
                .run(context -> assertThat(context).doesNotHaveBean(RejectSemicolonGatewayFilter.class));
    }

    @Configuration(proxyBeanMethods = false)
    @Import(RejectSemicolonGatewayFilter.class)
    static class RejectSemicolonOnlyConfiguration {
    }
}
