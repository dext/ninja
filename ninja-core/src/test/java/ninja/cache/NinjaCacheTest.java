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

import java.util.function.BiConsumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Named.named;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NinjaCacheTest {
    private static final String KEY = "key";
    private static final String VALUE = "value";
    private static final String EXPIRATION = "10s";
    private static final int EXPIRATION_IN_SECONDS = 10;

    @Mock
    Cache cache;

    @InjectMocks
    NinjaCache ninjaCache;

    @Test
    void add() {
        ninjaCache.add(KEY, VALUE, EXPIRATION);

        verify(cache).add(KEY, VALUE, EXPIRATION_IN_SECONDS);
    }

    @ParameterizedTest
    @MethodSource
    void rejectsAValueThatIsNotSerializable(BiConsumer<NinjaCache, Object> store) {
        assertThrows(CacheException.class, () -> store.accept(ninjaCache, new Object()));
    }

    static Stream<Named<BiConsumer<NinjaCache, Object>>> rejectsAValueThatIsNotSerializable() {
        return Stream.of(
                named("add", (cache, value) -> cache.add(null, value)),
                named("add with expiration", (cache, value) -> cache.add(null, value, null)),
                named("safeAdd", (cache, value) -> cache.safeAdd(null, value, null)),
                named("set", (cache, value) -> cache.set(null, value)),
                named("set with expiration", (cache, value) -> cache.set(null, value, null)),
                named("safeSet", (cache, value) -> cache.safeSet(null, value, null)),
                named("replace", (cache, value) -> cache.replace(null, value)),
                named("replace with expiration", (cache, value) -> cache.replace(null, value, null)),
                named("safeReplace", (cache, value) -> cache.safeReplace(null, value, null)));
    }

    @Test
    void safeAdd() {
        ninjaCache.safeAdd(KEY, VALUE, EXPIRATION);

        verify(cache).safeAdd(KEY, VALUE, EXPIRATION_IN_SECONDS);
    }

    @Test
    void addKeyValue() {
        ninjaCache.add(KEY, VALUE);

        verify(cache).add(KEY, VALUE, Integer.MAX_VALUE);
    }

    @Test
    void setKeyValueExpiration() {
        ninjaCache.set(KEY, VALUE, EXPIRATION);

        verify(cache).set(KEY, VALUE, EXPIRATION_IN_SECONDS);
    }

    @Test
    void safeSetKeyValue() {
        ninjaCache.safeSet(KEY, VALUE, EXPIRATION);

        verify(cache).safeSet(KEY, VALUE, EXPIRATION_IN_SECONDS);
    }

    @Test
    void setKeyValue() {
        ninjaCache.set(KEY, VALUE);

        verify(cache).set(KEY, VALUE, Integer.MAX_VALUE);
    }

    @Test
    void replaceKeyValueExpiration() {
        ninjaCache.replace(KEY, VALUE, EXPIRATION);

        verify(cache).replace(KEY, VALUE, EXPIRATION_IN_SECONDS);
    }

    @Test
    void safeReplaceKeyValueExpiration() {
        ninjaCache.safeReplace(KEY, VALUE, EXPIRATION);

        verify(cache).safeReplace(KEY, VALUE, EXPIRATION_IN_SECONDS);
    }

    @Test
    void replaceKeyValue() {
        ninjaCache.replace(KEY, VALUE);

        verify(cache).replace(KEY, VALUE, Integer.MAX_VALUE);
    }

    @Test
    void incrKeyBy() {
        int by = 99;

        ninjaCache.incr(KEY, by);

        verify(cache).incr(KEY, by);
    }

    @Test
    void incr() {
        ninjaCache.incr(KEY);

        verify(cache).incr(KEY, 1);
    }

    @Test
    void decrKeyBy() {
        int by = 99;

        ninjaCache.decr(KEY, by);

        verify(cache).decr(KEY, by);
    }

    @Test
    void decr() {
        ninjaCache.decr(KEY);

        verify(cache).decr(KEY, 1);
    }

    @Test
    void get() {
        ninjaCache.get(KEY);

        verify(cache).get(KEY);
    }

    @Test
    void getArray() {
        String[] keys = {"key1", "key2", "key3"};

        ninjaCache.get(keys);

        verify(cache).get(keys);
    }

    @Test
    void delete() {
        ninjaCache.delete(KEY);

        verify(cache).delete(KEY);
    }

    @Test
    void safeDelete() {
        ninjaCache.safeDelete(KEY);

        verify(cache).safeDelete(KEY);
    }

    @Test
    void clear() {
        ninjaCache.clear();
        verify(cache).clear();
    }

    @Test
    void getKeyClass() {
        when(cache.get(KEY)).thenReturn("a string");

        String result = ninjaCache.get(KEY, String.class);
        assertThat(result, equalTo("a string"));
    }
}
