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

import com.google.inject.Guice;
import com.google.inject.Injector;
import ninja.BaseAndClassicModules;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import static org.hamcrest.CoreMatchers.instanceOf;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ImplFromPropertiesFactoryTest {
    private static final Logger logger = LoggerFactory.getLogger(ImplFromPropertiesFactoryTest.class);
    private static final String PROPERTY = "i.am.a.test.implementation";
    // the factory loads the class by its binary name, which has a $ for a nested class
    private static final String MOCK_IMPLEMENTATION = "ninja.utils.ImplFromPropertiesFactoryTest$MockInterfaceImpl";

    private final NinjaPropertiesImpl ninjaProperties = NinjaPropertiesImpl.builder().withMode(NinjaMode.test).build();

    public interface MockInterface {
    }

    public static class MockInterfaceImpl implements MockInterface {
    }

    @Test
    void usesTheDefaultImplementationWhenNoneIsConfigured() {
        assertThat(factory(MOCK_IMPLEMENTATION, false).create(), instanceOf(MockInterfaceImpl.class));
    }

    @Test
    void usesTheConfiguredImplementation() {
        ninjaProperties.setProperty(PROPERTY, MOCK_IMPLEMENTATION);

        assertThat(factory(null, false).create(), instanceOf(MockInterfaceImpl.class));
    }

    @Test
    void missingImplementationFailsWhenTheFactoryIsCreated() {
        ninjaProperties.setProperty(PROPERTY, "does_not_exist");
        Injector injector = injector();

        assertThrows(RuntimeException.class, () -> factory(injector, null, false));
    }

    @ParameterizedTest
    @ValueSource(strings = {"does_not_exist", "java.lang.Object"})
    void deferredResolutionFailsOnCreate(String implementation) {
        ninjaProperties.setProperty(PROPERTY, implementation);
        ImplFromPropertiesFactory<MockInterface> factory = factory(null, true);

        assertThrows(RuntimeException.class, factory::create);
    }

    private ImplFromPropertiesFactory<MockInterface> factory(String defaultImplementation, boolean deferred) {
        return factory(injector(), defaultImplementation, deferred);
    }

    private ImplFromPropertiesFactory<MockInterface> factory(
            Injector injector, String defaultImplementation, boolean deferred) {
        return new ImplFromPropertiesFactory<>(injector, ninjaProperties, PROPERTY, MockInterface.class,
                defaultImplementation, deferred, logger);
    }

    private Injector injector() {
        return Guice.createInjector(new BaseAndClassicModules(ninjaProperties));
    }
}
