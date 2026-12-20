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

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.base.Charsets;

import io.netty.util.NettyRuntime;
import io.undertow.Undertow;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Fails if Boot BOM silently regresses CVE pin overrides after a parent bump.
 * Expected versions match root / spring-cloud-parent property overrides.
 */
class ManagedDependencyVersionsIT {

    // Keep in sync with root pom.xml / spring-cloud-parent/pom.xml overrides.
    static final String NETTY = "4.1.140.Final";
    static final String TOMCAT = "10.1.63";
    static final String UNDERTOW = "2.3.27.Final";
    // Updated together with BOM bumps in residual CVE hardening.
    static final String GUAVA = "33.7.2-jre";
    static final String JACKSON = "2.21.10";
    static final String LOG4J = "2.25.4";

    @Test
    void undertowPinned() {
        assertJarVersion(Undertow.class, "undertow-core", UNDERTOW);
    }

    @Test
    void nettyPinned() {
        assertJarVersion(NettyRuntime.class, "netty-common", NETTY);
    }

    @Test
    void jacksonDatabindPinned() {
        assertJarVersion(ObjectMapper.class, "jackson-databind", JACKSON);
    }

    @Test
    void guavaPinned() {
        assertJarVersion(Charsets.class, "guava", GUAVA);
    }

    @Test
    void log4jCorePinned() {
        assertJarVersion(org.apache.logging.log4j.core.Logger.class, "log4j-core", LOG4J);
    }

    @Test
    void tomcatEmbedNotOnClasspathOrPinnedWhenPresent() {
        // web-common excludes Tomcat; if a transitive pulls it, it must stay pinned.
        try {
            Class<?> clazz = Class.forName("org.apache.catalina.startup.Tomcat");
            assertJarVersion(clazz, "tomcat-embed-core", TOMCAT);
        }
        catch (ClassNotFoundException ignored) {
            // expected for Undertow-primary web-common
        }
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
        // Extra: Implementation-Version when present
        try (JarFile jar = new JarFile(path)) {
            String impl = jar.getManifest() == null ? null
                    : jar.getManifest().getMainAttributes().getValue("Implementation-Version");
            if (impl != null && !impl.isBlank()) {
                assertThat(impl).startsWith(expectedVersion.replace("-jre", "").replace(".Final", ""));
            }
        }
        catch (Exception ignored) {
            // path may be a directory in IDE runs; path assertion above is enough
        }
    }
}
