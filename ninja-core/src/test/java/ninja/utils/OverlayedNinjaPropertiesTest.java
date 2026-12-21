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

package ninja.utils;

import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.CoreMatchers.nullValue;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Named.named;

class OverlayedNinjaPropertiesTest {
    @AfterEach
    void clearSystemProperties() {
        System.clearProperty("key1");
        System.clearProperty("key2");
        System.clearProperty("key3");
    }

    @Test
    void returnsNullWhenThereIsNoValueAnywhere() {
        OverlayedNinjaProperties ninjaProperties = overlayed("conf/overlayed.empty.conf");

        assertThat(ninjaProperties.get("key1", null, null), is(nullValue()));
        assertThat(ninjaProperties.getInteger("key2", null, null), is(nullValue()));
        assertThat(ninjaProperties.getBoolean("key3", null, null), is(nullValue()));
    }

    @Test
    void defaultValueIsUsedWhenNothingElseIsSet() {
        OverlayedNinjaProperties ninjaProperties = overlayed("conf/overlayed.empty.conf");

        assertThat(ninjaProperties.get("key1", null, "default"), is("default"));
        assertThat(ninjaProperties.getInteger("key2", null, 0), is(0));
        assertThat(ninjaProperties.getBoolean("key3", null, true), is(true));
    }

    @Test
    void configurationWinsOverTheDefaultValue() {
        OverlayedNinjaProperties ninjaProperties = overlayed("conf/overlayed.conf");

        assertThat(ninjaProperties.get("key1", null, "default"), is("test1"));
        assertThat(ninjaProperties.getInteger("key2", null, 0), is(1));
        assertThat(ninjaProperties.getBoolean("key3", null, true), is(false));
    }

    @Test
    void systemPropertyWinsOverTheConfiguration() {
        OverlayedNinjaProperties ninjaProperties = overlayed("conf/overlayed.conf");
        setSystemProperties();

        assertThat(ninjaProperties.get("key1", null, "default"), is("system"));
        assertThat(ninjaProperties.getInteger("key2", null, 0), is(2));
        assertThat(ninjaProperties.getBoolean("key3", null, true), is(true));
    }

    @Test
    void currentValueWinsOverTheSystemProperty() {
        OverlayedNinjaProperties ninjaProperties = overlayed("conf/overlayed.conf");
        setSystemProperties();

        assertThat(ninjaProperties.get("key1", "current", "default"), is("current"));
        assertThat(ninjaProperties.getInteger("key2", 3, 0), is(3));
        assertThat(ninjaProperties.getBoolean("key3", false, true), is(false));
    }

    @ParameterizedTest
    @MethodSource
    void valueOfTheWrongTypeIsRejected(Consumer<OverlayedNinjaProperties> read) {
        OverlayedNinjaProperties ninjaProperties = new OverlayedNinjaProperties(NinjaPropertiesImpl.builder()
                .withMode(NinjaMode.dev)
                .externalConfiguration("conf/overlayed.bad.conf")
                .build());

        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> read.accept(ninjaProperties));

        assertThat(e.getMessage(), containsString("Unable to convert property"));
    }

    static Stream<Named<Consumer<OverlayedNinjaProperties>>> valueOfTheWrongTypeIsRejected() {
        return Stream.of(
                named("Integer", properties -> properties.getInteger("key2", null, null)),
                named("Long", properties -> properties.getLong("key2", null, null)),
                named("Boolean", properties -> properties.getBoolean("key3", null, null)));
    }

    private static OverlayedNinjaProperties overlayed(String externalConfiguration) {
        return new OverlayedNinjaProperties(NinjaPropertiesImpl.builder()
                .withMode(NinjaMode.prod)
                .externalConfiguration(externalConfiguration)
                .build());
    }

    private static void setSystemProperties() {
        System.setProperty("key1", "system");
        System.setProperty("key2", "2");
        System.setProperty("key3", "true");
    }
}
