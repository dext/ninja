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

package ninja.cache;

import ninja.BaseAndClassicModules;
import ninja.utils.NinjaConstant;
import ninja.utils.NinjaMode;
import ninja.utils.NinjaPropertiesImpl;

import org.junit.jupiter.api.Test;

import com.google.inject.Guice;
import com.google.inject.Injector;
import static org.hamcrest.CoreMatchers.instanceOf;
import static org.hamcrest.CoreMatchers.sameInstance;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CacheProviderTest {
    private final NinjaPropertiesImpl ninjaProperties = NinjaPropertiesImpl.builder().withMode(NinjaMode.test).build();

    @Test
    void usesEhCacheByDefault() {
        ninjaProperties.setProperty(NinjaConstant.CACHE_IMPLEMENTATION, null);

        assertThat(injector().getInstance(CacheProvider.class).get(), instanceOf(CacheEhCacheImpl.class));
    }

    @Test
    void usesTheConfiguredImplementation() {
        ninjaProperties.setProperty(NinjaConstant.CACHE_IMPLEMENTATION, CacheMemcachedImpl.class.getName());
        // just a dummy to test that loading works
        ninjaProperties.setProperty(NinjaConstant.MEMCACHED_HOST, "127.0.0.1:1234");

        assertThat(injector().getProvider(Cache.class).get(), instanceOf(CacheMemcachedImpl.class));
    }

    @Test
    void missingImplementationFailsOnUseNotOnCreation() {
        ninjaProperties.setProperty(NinjaConstant.CACHE_IMPLEMENTATION, "not_existing_implementation");
        Injector injector = injector();
        injector.getProvider(Cache.class);

        assertThrows(RuntimeException.class, () -> injector.getInstance(Cache.class));
    }

    @Test
    void providerAndCacheAreSingletons() {
        ninjaProperties.setProperty(NinjaConstant.CACHE_IMPLEMENTATION, CacheMockImpl.class.getCanonicalName());
        Injector injector = injector();

        CacheProvider cacheProvider = injector.getInstance(CacheProvider.class);
        Cache cache = cacheProvider.get();

        assertThat(injector.getInstance(CacheProvider.class), sameInstance(cacheProvider));
        assertThat(cacheProvider.get(), sameInstance(cache));
        assertThat(injector.getInstance(Cache.class), sameInstance(cache));
    }

    private Injector injector() {
        return Guice.createInjector(new BaseAndClassicModules(ninjaProperties));
    }
}
