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

import java.net.URI;
import java.util.List;
import javax.net.ssl.SSLContext;
import ninja.utils.ForwardingServiceLoader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.CoreMatchers.not;
import static org.hamcrest.CoreMatchers.nullValue;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class StandaloneHelperTest {
    @ParameterizedTest
    @ValueSource(strings = {"/mycontext", "/mycontext/hello"})
    void acceptsAValidContextPath(String contextPath) {
        assertDoesNotThrow(() -> StandaloneHelper.checkContextPath(contextPath));
    }

    @ParameterizedTest
    @ValueSource(strings = {"mycontext", "/mycontext/"})
    void contextPathMustStartButNotEndWithASlash(String contextPath) {
        assertThrows(IllegalArgumentException.class, () -> StandaloneHelper.checkContextPath(contextPath));
    }

    @Test
    void createDevelopmentSSLContext() throws Exception {
        URI keystoreUri = new URI(Standalone.DEFAULT_DEV_NINJA_SSL_KEYSTORE_URI);
        char[] keystorePassword = Standalone.DEFAULT_DEV_NINJA_SSL_KEYSTORE_PASSWORD.toCharArray();
        URI truststoreUri = new URI(Standalone.DEFAULT_DEV_NINJA_SSL_TRUSTSTORE_URI);
        char[] truststorePassword = Standalone.DEFAULT_DEV_NINJA_SSL_TRUSTSTORE_PASSWORD.toCharArray();

        SSLContext sslContext
            = StandaloneHelper.createSSLContext(keystoreUri, keystorePassword, truststoreUri, truststorePassword);

        assertThat(sslContext, is(not(nullValue())));
    }

    @Test
    void unknownClassInTheSystemPropertyFails() {
        Exception e = assertThrows(Exception.class,
                () -> StandaloneHelper.resolveStandaloneClass("sys_prop_does_not_exist", null, null));

        assertThat(e.getMessage(), containsString("sys_prop_does_not_exist"));
    }

    @Test
    void findsTheClassWithTheServiceLoader() throws Exception {
        Class<? extends Standalone> resolved =
                StandaloneHelper.resolveStandaloneClass(null, serviceLoaderWith(new MockStandalone()), "default_does_not_exist");

        assertEquals(MockStandalone.class, resolved);
    }

    @Test
    void unknownDefaultClassFails() {
        ForwardingServiceLoader<Standalone> emptyServiceLoader = serviceLoaderWith();

        Exception e = assertThrows(Exception.class,
                () -> StandaloneHelper.resolveStandaloneClass(null, emptyServiceLoader, "default_does_not_exist"));

        assertThat(e.getMessage(), containsString("default_does_not_exist"));
    }

    @SuppressWarnings("unchecked")
    private static ForwardingServiceLoader<Standalone> serviceLoaderWith(Standalone... standalones) {
        ForwardingServiceLoader<Standalone> serviceLoader = mock(ForwardingServiceLoader.class);
        when(serviceLoader.iterator()).thenReturn(List.of(standalones).iterator());
        return serviceLoader;
    }
}
