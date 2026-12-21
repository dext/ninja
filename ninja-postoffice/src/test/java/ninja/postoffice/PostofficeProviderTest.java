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

package ninja.postoffice;

import ninja.utils.NinjaMode;
import ninja.utils.NinjaPropertiesImpl;

import org.junit.jupiter.api.Test;

import com.google.inject.Guice;
import com.google.inject.Injector;
import ninja.BaseAndClassicModules;
import ninja.postoffice.mock.PostofficeMockImpl;
import static org.hamcrest.CoreMatchers.instanceOf;
import static org.hamcrest.CoreMatchers.sameInstance;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PostofficeProviderTest {
    private final NinjaPropertiesImpl ninjaProperties = NinjaPropertiesImpl.builder().withMode(NinjaMode.test).build();

    @Test
    void usesTheMockInTestMode() {
        ninjaProperties.setProperty(PostofficeConstant.postofficeImplementation, null);

        assertThat(injector().getInstance(PostofficeProvider.class).get(), instanceOf(PostofficeMockImpl.class));
    }

    @Test
    void missingImplementationFailsOnUseNotOnCreation() {
        ninjaProperties.setProperty(PostofficeConstant.postofficeImplementation, "not_existing_implementation");
        Injector injector = injector();
        injector.getProvider(Postoffice.class);

        assertThrows(RuntimeException.class, () -> injector.getInstance(Postoffice.class));
    }

    @Test
    void providerAndPostofficeAreSingletons() {
        ninjaProperties.setProperty(PostofficeConstant.postofficeImplementation, null);
        Injector injector = injector();

        PostofficeProvider provider = injector.getInstance(PostofficeProvider.class);
        Postoffice postoffice = provider.get();

        assertThat(injector.getInstance(PostofficeProvider.class), sameInstance(provider));
        assertThat(provider.get(), sameInstance(postoffice));
        assertThat(injector.getInstance(Postoffice.class), sameInstance(postoffice));
    }

    private Injector injector() {
        return Guice.createInjector(new BaseAndClassicModules(ninjaProperties));
    }
}
