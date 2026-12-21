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

import com.google.common.collect.ImmutableMap;
import com.google.inject.AbstractModule;
import com.google.inject.Guice;
import com.google.inject.Inject;
import javax.inject.Named;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class NinjaPropertiesImplTest {
    @AfterEach
    void tearDown() {
        System.clearProperty(NinjaProperties.NINJA_EXTERNAL_CONF);
        System.clearProperty(NinjaConstant.MODE_KEY_NAME);
        System.clearProperty("unit.test.123");
        System.clearProperty("%dev.unit.test.123");
    }

    @ParameterizedTest
    @CsvSource({"test, test_testproperty", "dev, dev_testproperty", "prod, testproperty_without_prefix"})
    void readsTheValueOfTheCurrentMode(NinjaMode mode, String expectedValue) {
        assertThat(NinjaPropertiesImpl.builder().withMode(mode).build().get("testproperty")).isEqualTo(expectedValue);
    }

    @ParameterizedTest
    @EnumSource(names = {"dev", "prod"})
    void readsAValueThatIsTheSameInEveryMode(NinjaMode mode) {
        NinjaPropertiesImpl ninjaProperties = NinjaPropertiesImpl.builder().withMode(mode).build();

        assertThat(ninjaProperties.get(NinjaConstant.applicationSecret)).isEqualTo("secret");
    }

    @Test
    void getOrDie() {
        NinjaPropertiesImpl ninjaPropertiesImpl = NinjaPropertiesImpl.builder().withMode(NinjaMode.dev).build();

        assertThat(ninjaPropertiesImpl.getOrDie("testproperty")).isEqualTo("dev_testproperty");

        assertThrows(RuntimeException.class, () -> ninjaPropertiesImpl.getOrDie("a_propert_that_is_not_in_the_file"));
    }

    @Test
    void getBooleanParsing() {
        NinjaPropertiesImpl ninjaPropertiesImpl = NinjaPropertiesImpl.builder().withMode(NinjaMode.dev).build();
        assertThat(ninjaPropertiesImpl.getBoolean("booleanTestTrue")).isTrue();

        assertThat(ninjaPropertiesImpl.getBoolean("booleanTestFalse")).isFalse();

        assertThat(ninjaPropertiesImpl.getBoolean("booleanNotValid")).isNull();
    }

    @Test
    void getBooleanOrDie() {
        NinjaPropertiesImpl ninjaPropertiesImpl = NinjaPropertiesImpl.builder().withMode(NinjaMode.dev).build();

        assertThat(ninjaPropertiesImpl.getBooleanOrDie("booleanTestTrue")).isTrue();

        assertThrows(RuntimeException.class, () -> ninjaPropertiesImpl.getBooleanOrDie("booleanNotValid"));
    }

    @Test
    void getIntegerParsing() {
        NinjaPropertiesImpl ninjaPropertiesImpl = NinjaPropertiesImpl.builder().withMode(NinjaMode.dev).build();

        assertThat(ninjaPropertiesImpl.getInteger("integerTest")).isEqualTo(123456789);

        assertThat(ninjaPropertiesImpl.getInteger("integerNotValid")).isNull();
    }

    @Test
    void getIntegerOrDie() {
        NinjaPropertiesImpl ninjaPropertiesImpl = NinjaPropertiesImpl.builder().withMode(NinjaMode.dev).build();

        assertThat(ninjaPropertiesImpl.getIntegerOrDie("integerTest")).isEqualTo(123456789);

        assertThrows(RuntimeException.class, () -> ninjaPropertiesImpl.getIntegerOrDie("integerNotValid"));
    }

    @Test
    void propertiesBoundInGuice() {
        final NinjaPropertiesImpl props = NinjaPropertiesImpl.builder().withMode(NinjaMode.dev).build();
        MockService service = Guice.createInjector(new AbstractModule() {
            @Override
            protected void configure() {
                props.bindProperties(binder());
            }
        }).getInstance(MockService.class);
        assertThat(service.applicationSecret).isNotNull();
        assertThat(service.applicationSecret).isEqualTo("secret");
    }

    public static class MockService {
        @Inject
        @Named(NinjaConstant.applicationSecret)
        public String applicationSecret;
    }

    @Test
    void referencingOfPropertiesWorks() {
        NinjaProperties ninjaProperties = NinjaPropertiesImpl.builder().withMode(NinjaMode.dev).build();

        // this is testing if referencing of properties works with external
        // configurations
        // and application.conf: (fullServerName=${serverName}:${serverPort})
        assertThat(ninjaProperties.get("fullServerName")).isEqualTo("http://myserver.com:80");
    }

    @Test
    void loadingOfExternalConfFile() {
        // we can set an external conf file by setting the following system
        // property:
        System.setProperty(NinjaProperties.NINJA_EXTERNAL_CONF,
                "conf/heroku.conf");

        NinjaProperties ninjaProperties = NinjaPropertiesImpl.builder().withMode(NinjaMode.dev).build();

        // we expect that the original application secret gets overwritten:
        assertThat(ninjaProperties.get(NinjaConstant.applicationSecret)).isEqualTo("secretForHeroku");

        // and make sure other properties of heroku.conf get loaded as well:
        assertThat(ninjaProperties.get("heroku.special.property")).isEqualTo("some special parameter");

        // this is testing if referencing of properties works with external
        // configurations
        // and application.conf (fullServerName=${serverName}:${serverPort})
        assertThat(ninjaProperties.get("fullServerName")).isEqualTo("http://myapp.herokuapp.com:80");
    }

    @Test
    void loadingOfExternalConfFileOverridesSystemProperty() {
        // we can set an external conf file by setting the following system property
        System.setProperty(NinjaProperties.NINJA_EXTERNAL_CONF,
                "conf/filedoesnotexist.conf");

        // instantiate the properties, but provide a different one
        NinjaProperties ninjaProperties = NinjaPropertiesImpl.builder()
                .withMode(NinjaMode.dev)
                .externalConfiguration("conf/heroku.conf")
                .build();

        // we expect that the original application secret gets overwritten:
        assertThat(ninjaProperties.get(NinjaConstant.applicationSecret)).isEqualTo("secretForHeroku");

        // and make sure other properties of heroku.conf get loaded as well:
        assertThat(ninjaProperties.get("heroku.special.property")).isEqualTo("some special parameter");

        // this is testing if referencing of properties works with external
        // configurations
        // and application.conf (fullServerName=${serverName}:${serverPort})
        assertThat(ninjaProperties.get("fullServerName")).isEqualTo("http://myapp.herokuapp.com:80");
    }

    @Test
    void loadingOfExternalConfigurationFileWorksAndPrefixedConfigurationsSetRead() {
        // we can set an external conf file by setting the following system
        // property:
        System.setProperty(NinjaProperties.NINJA_EXTERNAL_CONF,
                "conf/heroku.conf");

        NinjaProperties ninjaProperties = NinjaPropertiesImpl.builder().withMode(NinjaMode.test).build();

        // this is testing if referencing of properties works with external
        // configurations
        // and application.conf (fullServerName=${serverName}:${serverPort})
        // It also will be different as we are in "test" mode:
        // "myapp-test" is the important thing here.
        assertThat(ninjaProperties.get("fullServerName")).isEqualTo("http://myapp-test.herokuapp.com:80");
    }

    @Test
    void utf8Works() {
        NinjaProperties ninjaProperties = NinjaPropertiesImpl.builder().withMode(NinjaMode.dev).build();
        // We test this: utf8Test=this is utf8: öäü
        assertThat(ninjaProperties.get("utf8Test")).isEqualTo("this is utf8: öäü");
    }

    @Test
    void externalConfigLoadingBreaksWhenFileDoesNotExist() {
        // we can set an external conf file by setting the following system
        // property:
        System.setProperty(NinjaProperties.NINJA_EXTERNAL_CONF, "conf/non_existing.conf");

        assertThrows(RuntimeException.class, () -> NinjaPropertiesImpl.builder().withMode(NinjaMode.dev).build());
    }

    @Test
    void getWithDefault() {
        NinjaProperties ninjaProperties = NinjaPropertiesImpl.builder().withMode(NinjaMode.dev).build();

        // test default works when property not there:
        assertThat(ninjaProperties.getWithDefault("non_existsing_property_to_check_defaults", "default")).isEqualTo("default");

        // test default works when property is there: => we are int dev mode...
        assertThat(ninjaProperties.getWithDefault("testproperty", "default")).isEqualTo("dev_testproperty");
    }

    @Test
    void getIntegerWithDefault() {
        NinjaProperties ninjaProperties = NinjaPropertiesImpl.builder().withMode(NinjaMode.dev).build();

        // test default works when property not there:
        assertThat(ninjaProperties.getIntegerWithDefault("non_existsing_property_to_check_defaults", 1)).isEqualTo(Integer.valueOf(1));

        // test default works when property is there:
        assertThat(ninjaProperties.getIntegerWithDefault("integerTest", 1)).isEqualTo(Integer.valueOf(123456789));
    }

    @Test
    void getBooleanWithDefault() {
        NinjaProperties ninjaProperties = NinjaPropertiesImpl.builder().withMode(NinjaMode.dev).build();

        // test default works when property not there:
        assertThat(ninjaProperties.getBooleanWithDefault("non_existsing_property_to_check_defaults", true)).isTrue();

        // test default works when property is there:
        assertThat(ninjaProperties.getBooleanWithDefault("booleanTestTrue", false)).isTrue();
    }

    @Test
    void getStringArrayWorks() {
        NinjaProperties ninjaProperties = NinjaPropertiesImpl.builder().withMode(NinjaMode.dev).build();

        // test default works when property not there:
        assertThat(ninjaProperties.get("getOneElementStringArray")).isEqualTo("one");
        assertThat(ninjaProperties.getStringArray("getOneElementStringArray")[0]).isEqualTo("one");
        assertThat(ninjaProperties.get("getMultipleElementStringArrayWithSpaces")).isEqualTo("one , me");
        assertThat(ninjaProperties.getStringArray("getMultipleElementStringArrayWithSpaces")[0]).isEqualTo("one");
        assertThat(ninjaProperties.getStringArray("getMultipleElementStringArrayWithSpaces")[1]).isEqualTo("me");
        assertThat(ninjaProperties.get("getMultipleElementStringArrayWithoutSpaces")).isEqualTo("one,me");
        assertThat(ninjaProperties.getStringArray("getMultipleElementStringArrayWithoutSpaces")[0]).isEqualTo("one");
        assertThat(ninjaProperties.getStringArray("getMultipleElementStringArrayWithoutSpaces")[1]).isEqualTo("me");
    }

    @Test
    void readsAPropertyFromTheExternalConfiguration() {
        assertThat(devPropertiesWithExternalConf().get("unit.test.123")).isEqualTo("123-value-via-external-conf");
    }

    @Test
    void systemPropertyOverridesTheExternalConfiguration() {
        System.setProperty("unit.test.123", "123-value-via-system-property");

        assertThat(devPropertiesWithExternalConf().get("unit.test.123")).isEqualTo("123-value-via-system-property");
    }

    @Test
    void prefixedSystemPropertyOverridesBoth() {
        System.setProperty("unit.test.123", "123-value-via-system-property");
        System.setProperty("%dev.unit.test.123", "123-value-via-prefixed-system-property");

        assertThat(devPropertiesWithExternalConf().get("unit.test.123")).isEqualTo("123-value-via-prefixed-system-property");
    }

    private static NinjaProperties devPropertiesWithExternalConf() {
        return NinjaPropertiesImpl.builder()
                .withMode(NinjaMode.dev)
                .externalConfiguration("conf/system_property.conf")
                .build();
    }

    @Test
    void programmaticallyOverridingPropertiesWorks() {
        // given initially serverPort=80...
        NinjaProperties originalNinjaProperties = NinjaPropertiesImpl.builder().withMode(NinjaMode.dev).build();
        assertThat(originalNinjaProperties.getInteger("serverPort")).isEqualTo(80);

        // when
        NinjaProperties actualProperties = NinjaPropertiesImpl.builder()
                .withMode(NinjaMode.dev)
                .overrideProperties(ImmutableMap.of("serverPort", "1001"))
                .build();

        // then
        assertThat(actualProperties.getInteger("serverPort")).isEqualTo(1001);
    }
}
