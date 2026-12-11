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

import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;

/**
 * Second pass for CVE-2026-59414 after bootstrap {@code PropertySourceLocator} values are present.
 * Kept separate from the {@link TrailingSlashPathNormalizeEnvironmentPostProcessor} so that EPP
 * instantiation can require {@code DeferredLogFactory} without a competing no-arg constructor.
 */
public class TrailingSlashPathNormalizeApplicationContextInitializer
        implements ApplicationContextInitializer<ConfigurableApplicationContext> {

    private final TrailingSlashPathNormalizeEnvironmentPostProcessor delegate =
            new TrailingSlashPathNormalizeEnvironmentPostProcessor(destination -> destination.get());

    @Override
    public void initialize(ConfigurableApplicationContext applicationContext) {
        delegate.normalize(applicationContext.getEnvironment(), true);
    }
}
