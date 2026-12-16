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
package io.github.opensabe.spring.cloud.parent.gateway.config;

import java.util.ArrayList;
import java.util.List;

import org.springframework.boot.context.properties.ConfigurationProperties;

import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Forward-compatible with Spring Cloud Gateway's websocket allow-list properties
 * (CVE-2026-59428 mitigation on unpatched Gateway 4.3.x).
 */
@Data
@NoArgsConstructor
@ConfigurationProperties(prefix = WebsocketOriginProperties.PREFIX)
public class WebsocketOriginProperties {

    public static final String PREFIX = "spring.cloud.gateway.server.webflux.websocket";

    /**
     * Exact origins allowed in addition to same-origin (e.g. {@code https://example.com}), or {@code *}.
     */
    private List<String> allowedOrigins = new ArrayList<>();

    /**
     * Origin patterns allowed in addition to same-origin (e.g. {@code https://*.example.com}).
     */
    private List<String> allowedOriginPatterns = new ArrayList<>();
}
