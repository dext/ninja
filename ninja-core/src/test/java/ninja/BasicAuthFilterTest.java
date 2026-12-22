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

package ninja;

import ninja.session.Session;
import ninja.utils.NinjaConstant;
import ninja.utils.NinjaProperties;
import org.apache.commons.codec.binary.Base64;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class BasicAuthFilterTest {
    @Mock
    private NinjaProperties ninjaProperties;

    @Mock
    private Context context;

    @Mock
    private Session sessionCookie;

    @Mock
    private FilterChain filterChain;

    @Mock
    private Ninja ninja;

    @Mock
    private Result result;

    private BasicAuthFilter basicAuthFilter;

    @BeforeEach
    void setup() {
        when(ninjaProperties.getWithDefault(NinjaConstant.applicationName, "Ninja")).thenReturn("Ninja");

        basicAuthFilter = new BasicAuthFilter(ninja, ninjaProperties,
                (username, password) -> "james".equals(username) && "bond".equals(password));
    }

    private void expectChallenge() {
        when(ninja.getUnauthorizedResult(context)).thenReturn(result);
        when(result.addHeader(Result.WWW_AUTHENTICATE, "Basic realm=\"Ninja\"")).thenReturn(result);
    }

    @Test
    void requestWithoutSessionIsRefused() {
        when(ninja.getUnauthorizedResult(context)).thenReturn(result);
        when(context.getSession()).thenReturn(null);

        assertSame(result, basicAuthFilter.filter(filterChain, context));

        verifyNoInteractions(filterChain);
    }

    @Test
    void requestWithoutCredentialsIsChallenged() {
        expectChallenge();
        when(context.getSession()).thenReturn(sessionCookie);
        when(sessionCookie.get(SecureFilter.USERNAME)).thenReturn(null);

        assertSame(result, basicAuthFilter.filter(filterChain, context));

        verifyNoInteractions(filterChain);
    }

    @Test
    void sessionWithAUsernamePasses() {
        when(context.getSession()).thenReturn(sessionCookie);
        when(sessionCookie.get(SecureFilter.USERNAME)).thenReturn("myname");

        basicAuthFilter.filter(filterChain, context);

        verify(filterChain).next(context);
    }

    @Test
    void requestWithInvalidCredentialsIsChallenged() {
        expectChallenge();
        when(context.getSession()).thenReturn(sessionCookie);
        when(sessionCookie.get(SecureFilter.USERNAME)).thenReturn(null);
        when(context.getHeader("Authorization")).thenReturn(auth("test", "user"));

        assertSame(result, basicAuthFilter.filter(filterChain, context));

        verifyNoInteractions(filterChain);
    }

    @Test
    void requestWithValidCredentialsPasses() {
        when(context.getSession()).thenReturn(sessionCookie);
        when(sessionCookie.get(SecureFilter.USERNAME)).thenReturn(null);
        when(context.getHeader("Authorization")).thenReturn(auth("james", "bond"));

        basicAuthFilter.filter(filterChain, context);

        verify(filterChain).next(context);
    }

    private String auth(String username, String password) {
        return "Basic "
                + Base64.encodeBase64String((username + ":" + password)
                        .getBytes(UTF_8));
    }
}
