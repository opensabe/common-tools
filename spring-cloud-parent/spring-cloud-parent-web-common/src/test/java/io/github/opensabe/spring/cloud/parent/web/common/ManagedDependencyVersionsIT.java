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
package io.github.opensabe.spring.cloud.parent.web.common;

import java.net.URL;
import java.security.CodeSource;
import java.util.jar.JarFile;

import org.junit.jupiter.api.Test;

import org.apache.commons.lang3.StringUtils;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.google.common.base.Charsets;

import io.netty.util.NettyRuntime;
import io.undertow.Undertow;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * LTS pin gate: Netty/Tomcat/Undertow/Guava plus TC-driven jackson-annotations / commons-lang3
 * (no Jackson 2.21 / Boot 3.5 sync). Annotations may be slightly newer than Boot 3.0.9 databind 2.14.
 */
class ManagedDependencyVersionsIT {

    static final String NETTY = "4.1.140.Final";
    static final String TOMCAT = "10.1.63";
    static final String UNDERTOW = "2.3.27.Final";
    static final String GUAVA = "33.7.2-jre";
    static final String JACKSON_ANNOTATIONS = "2.15.4";
    static final String COMMONS_LANG3 = "3.17.0";

    @Test
    void undertowPinned() {
        assertJarVersion(Undertow.class, "undertow-core", UNDERTOW);
    }

    @Test
    void nettyPinned() {
        assertJarVersion(NettyRuntime.class, "netty-common", NETTY);
    }

    @Test
    void guavaPinned() {
        assertJarVersion(Charsets.class, "guava", GUAVA);
    }

    @Test
    void tomcatEmbedNotOnClasspathOrPinnedWhenPresent() {
        try {
            Class<?> clazz = Class.forName("org.apache.catalina.startup.Tomcat");
            assertJarVersion(clazz, "tomcat-embed-core", TOMCAT);
        }
        catch (ClassNotFoundException ignored) {
        }
    }

    @Test
    void jacksonAnnotationsPinnedForTestcontainers() {
        assertJarVersion(JsonProperty.class, "jackson-annotations", JACKSON_ANNOTATIONS);
    }

    @Test
    void commonsLang3PinnedForTestcontainers() {
        assertJarVersion(StringUtils.class, "commons-lang3", COMMONS_LANG3);
    }

    private static void assertJarVersion(Class<?> type, String artifactId, String expectedVersion) {
        CodeSource source = type.getProtectionDomain().getCodeSource();
        assertThat(source).as("%s code source", type.getName()).isNotNull();
        URL location = source.getLocation();
        assertThat(location).isNotNull();
        String path = location.getPath();
        assertThat(path)
                .as("%s jar path should contain %s-%s", artifactId, artifactId, expectedVersion)
                .contains(artifactId + "-" + expectedVersion);
        try (JarFile jar = new JarFile(path)) {
            String impl = jar.getManifest() == null ? null
                    : jar.getManifest().getMainAttributes().getValue("Implementation-Version");
            if (impl != null && !impl.isBlank()) {
                assertThat(impl).startsWith(expectedVersion.replace("-jre", "").replace(".Final", ""));
            }
        }
        catch (Exception ignored) {
        }
    }
}
