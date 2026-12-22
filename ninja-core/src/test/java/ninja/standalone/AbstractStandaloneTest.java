/**
 * Copyright (C) the original author or authors.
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

package ninja.standalone;

import java.util.Optional;
import ninja.utils.NinjaConstant;
import ninja.utils.NinjaMode;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.CoreMatchers.endsWith;
import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.CoreMatchers.not;
import static org.hamcrest.CoreMatchers.nullValue;
import static org.hamcrest.CoreMatchers.startsWith;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AbstractStandaloneTest {
    @AfterEach
    void clearSystemProperties() {
        System.clearProperty(NinjaConstant.MODE_KEY_NAME);
        System.clearProperty(Standalone.KEY_NINJA_HOST);
        System.clearProperty(Standalone.KEY_NINJA_PORT);
        System.clearProperty(Standalone.KEY_NINJA_CONTEXT_PATH);
        System.clearProperty(Standalone.KEY_NINJA_IDLE_TIMEOUT);
    }

    @Test
    void ninjaModeOnConstructor() {
        System.setProperty(NinjaConstant.MODE_KEY_NAME, "dev");

        MockStandalone standalone = new MockStandalone();

        assertThat(standalone.getNinjaMode(), is(NinjaMode.dev));
    }

    @Test
    void manuallySetExternalConfiguration() throws Exception {
        MockStandalone standalone = new MockStandalone()
                .externalConfigurationPath("conf/standalone.conf");

        // port is still null (before configuration)
        assertThat(standalone.getPort(), is(nullValue()));

        standalone.configure();

        // ninja.port in explicit external config worked to override default
        assertThat(standalone.getPort(), is(9000));
    }

    @Test
    void defaultsAreUsedWhenNothingIsConfigured() throws Exception {
        MockStandalone standalone = new MockStandalone().configure();

        assertThat(standalone.getExternalConfigurationPath(), is(Optional.empty()));
        assertSettings(standalone, NinjaMode.prod, Standalone.DEFAULT_CONTEXT_PATH, Standalone.DEFAULT_HOST,
                Standalone.DEFAULT_PORT, Standalone.DEFAULT_IDLE_TIMEOUT);
    }

    @Test
    void externalConfigurationWinsOverDefaults() throws Exception {
        MockStandalone standalone = new MockStandalone()
                .externalConfigurationPath("conf/standalone.conf")
                .configure();

        assertThat(standalone.getExternalConfigurationPath(), is(Optional.of("conf/standalone.conf")));
        assertSettings(standalone, NinjaMode.prod, "/mycontext", "1.1.1.1", 9000, 60000L);
    }

    @Test
    void systemPropertiesWinOverTheExternalConfiguration() throws Exception {
        setSystemProperties();

        MockStandalone standalone = new MockStandalone()
                .externalConfigurationPath("conf/standalone.conf")
                .configure();

        assertThat(standalone.getExternalConfigurationPath(), is(Optional.of("conf/standalone.conf")));
        assertSettings(standalone, NinjaMode.dev, "/yourcontext", "2.2.2.2", 9001, 80000L);
    }

    @Test
    void explicitValuesWinOverSystemProperties() throws Exception {
        setSystemProperties();

        MockStandalone standalone = new MockStandalone()
                .externalConfigurationPath("conf/standalone.conf")
                .host("3.3.3.3")
                .port(9002)
                .contextPath("/othercontext")
                .idleTimeout(70000L)
                .ninjaMode(NinjaMode.test)
                .configure();

        assertThat(standalone.getExternalConfigurationPath(), is(Optional.of("conf/standalone.conf")));
        assertSettings(standalone, NinjaMode.test, "/othercontext", "3.3.3.3", 9002, 70000L);
    }

    private static void setSystemProperties() {
        System.setProperty(NinjaConstant.MODE_KEY_NAME, "dev");
        System.setProperty(Standalone.KEY_NINJA_HOST, "2.2.2.2");
        System.setProperty(Standalone.KEY_NINJA_PORT, "9001");
        System.setProperty(Standalone.KEY_NINJA_CONTEXT_PATH, "/yourcontext");
        System.setProperty(Standalone.KEY_NINJA_IDLE_TIMEOUT, "80000");
    }

    private static void assertSettings(MockStandalone standalone, NinjaMode mode, String contextPath, String host,
            Integer port, Long idleTimeout) {
        assertThat(standalone.getNinjaMode(), is(mode));
        assertThat(standalone.getContextPath(), is(contextPath));
        assertThat(standalone.getHost(), is(host));
        assertThat(standalone.getPort(), is(port));
        assertThat(standalone.getIdleTimeout(), is(idleTimeout));
    }

    @Test
    void ninjaPropertiesThrowsExceptionUntilConfigured() throws Exception {
        MockStandalone standalone = new MockStandalone()
                .externalConfigurationPath("conf/standalone.conf");

        IllegalStateException e = assertThrows(IllegalStateException.class, () -> standalone.getNinjaProperties());
        assertThat(e.getMessage(), containsString("configure() not called"));

        standalone.configure();

        assertThat(standalone.getNinjaProperties(), is(not(nullValue())));
    }

    @Test
    void urlUsesLocalhostInLieuOfNull() throws Exception {
        MockStandalone standalone = new MockStandalone()
                .configure();

        assertThat(standalone.getServerUrls().get(0), is("http://localhost:8080"));
        assertThat(standalone.getBaseUrls().get(0), is("http://localhost:8080"));
    }

    @Test
    void urlIncludesContext() throws Exception {
        MockStandalone standalone = new MockStandalone()
                .host("1.1.1.1")
                .contextPath("/mycontext")
                .configure();

        assertThat(standalone.getServerUrls().get(0), is("http://1.1.1.1:8080"));
        assertThat(standalone.getBaseUrls().get(0), is("http://1.1.1.1:8080/mycontext"));
    }

    @Test
    void urlExcludesWellKnownPorts() throws Exception {
        MockStandalone standalone = new MockStandalone()
                .host("1.1.1.1")
                .port(80)
                .contextPath("/mycontext")
                .configure();

        assertThat(standalone.getServerUrls().get(0), is("http://1.1.1.1"));
        assertThat(standalone.getBaseUrls().get(0), is("http://1.1.1.1/mycontext"));
    }

    @Test
    void ninjaPropertiesServerNameSetAfterConfigure() throws Exception {
        MockStandalone standalone = new MockStandalone()
                .host("1.1.1.1")
                .configure();

        assertThat(standalone.getNinjaProperties().get(NinjaConstant.serverName), is("http://1.1.1.1:8080"));
    }

    @Test
    void ninjaPropertiesServerNameSetButOnlyIfNotInConfigFile() throws Exception {
        MockStandalone standalone = new MockStandalone()
                .externalConfigurationPath("conf/standalone.with.servername.conf")
                .host("1.1.1.1")
                .configure();

        assertThat(standalone.getNinjaProperties().get(NinjaConstant.serverName), is("http://www.example.com:8080"));
    }

    @Test
    void injectorOnlyAvailableAfterStart() throws Exception {
        MockStandalone standalone = new MockStandalone();

        IllegalStateException e = assertThrows(IllegalStateException.class, () -> standalone.getInjector());
        assertThat(e.getMessage(), containsString("start() not called"));

        standalone.start();

        assertThat(standalone.getInjector(), is(not(nullValue())));
    }

    @Test
    void validateContextPath() throws Exception {
        MockStandalone standalone = new MockStandalone()
            .externalConfigurationPath("conf/standalone.with.badcontext.conf");

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> standalone.configure());
        assertThat(e.getMessage(), containsString("context"));

        standalone.contextPath("/goodcontext").configure();
    }

    @Test
    void noPortsEnabled() throws Exception {
        MockStandalone standalone = new MockStandalone().port(-1);

        IllegalStateException e = assertThrows(IllegalStateException.class, standalone::configure);
        assertThat(e.getMessage(), containsString("ports were disabled"));
    }

    @Test
    void randomPortAssigned() throws Exception {
        MockStandalone standalone = new MockStandalone()
                .port(0)
                .configure();

        assertThat(standalone.getPort(), is(not(0)));
        assertThat(standalone.isPortEnabled(), is(true));
        assertThat(standalone.isSslPortEnabled(), is(false));
    }

    @Test
    void sslRandomPortAssigned() throws Exception {
        MockStandalone standalone = new MockStandalone()
                .port(-1)
                .sslPort(0)
                .configure();

        assertThat(standalone.getSslPort(), is(not(0)));
    }

    @Test
    void sslConfiguration() throws Exception {
        MockStandalone standalone = new MockStandalone()
                .port(-1)
                .sslPort(8443)
                .start();

        assertThat(standalone.getSslPort(), is(not(0)));
        assertThat(standalone.isPortEnabled(), is(false));
        assertThat(standalone.isSslPortEnabled(), is(true));
        assertThat(standalone.getServerUrls().size(), is(1));
        assertThat(standalone.getServerUrls().get(0), endsWith(":8443"));
        assertThat(standalone.getServerUrls().get(0), startsWith("https://"));
    }
}
