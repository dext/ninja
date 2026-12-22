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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SecureFilterTest {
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

    private SecureFilter secureFilter;

    @BeforeEach
    void setup() {
        secureFilter = new SecureFilter(ninja);
    }

    @Test
    void requestWithoutSessionIsForbidden() {
        when(ninja.getForbiddenResult(context)).thenReturn(result);
        when(context.getSession()).thenReturn(null);

        assertSame(result, secureFilter.filter(filterChain, context));

        verifyNoInteractions(filterChain);
    }

    @Test
    void sessionWithoutUsernameIsForbidden() {
        when(ninja.getForbiddenResult(context)).thenReturn(result);
        when(context.getSession()).thenReturn(sessionCookie);
        when(sessionCookie.get(SecureFilter.USERNAME)).thenReturn(null);

        assertSame(result, secureFilter.filter(filterChain, context));

        verifyNoInteractions(filterChain);
    }

    @Test
    void sessionWithAUsernamePasses() {
        when(context.getSession()).thenReturn(sessionCookie);
        when(sessionCookie.get(SecureFilter.USERNAME)).thenReturn("myname");

        secureFilter.filter(filterChain, context);

        verify(filterChain).next(context);
    }

    @Test
    void usernameIsCorrect() {
        assertThat(SecureFilter.USERNAME, equalTo("username"));
    }
}
