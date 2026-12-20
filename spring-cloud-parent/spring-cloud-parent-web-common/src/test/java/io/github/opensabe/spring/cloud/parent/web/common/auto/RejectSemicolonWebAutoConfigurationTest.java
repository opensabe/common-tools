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
package io.github.opensabe.spring.cloud.parent.web.common.auto;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.boot.web.servlet.FilterRegistrationBean;
import org.springframework.core.Ordered;

import io.github.opensabe.spring.cloud.parent.web.common.filter.RejectSemicolonServletFilter;

import static org.assertj.core.api.Assertions.assertThat;

class RejectSemicolonWebAutoConfigurationTest {

    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
            .withConfiguration(AutoConfigurations.of(RejectSemicolonWebAutoConfiguration.class));

    @Test
    void registersFilterByDefaultWithExpectedOrder() {
        runner.run(context -> {
            assertThat(context).hasSingleBean(FilterRegistrationBean.class);
            @SuppressWarnings("unchecked")
            FilterRegistrationBean<RejectSemicolonServletFilter> bean =
                    context.getBean(FilterRegistrationBean.class);
            assertThat(bean.getFilter()).isInstanceOf(RejectSemicolonServletFilter.class);
            assertThat(bean.getOrder()).isEqualTo(Ordered.HIGHEST_PRECEDENCE + 20);
            assertThat(bean.getOrder()).isEqualTo(RejectSemicolonServletFilter.ORDER);
        });
    }

    @Test
    void disabledWhenPropertyFalse() {
        runner.withPropertyValues("opensabe.http.reject-semicolon.enabled=false")
                .run(context -> assertThat(context).doesNotHaveBean(FilterRegistrationBean.class));
    }
}
