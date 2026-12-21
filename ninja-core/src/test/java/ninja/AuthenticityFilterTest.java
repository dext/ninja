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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthenticityFilterTest {
    @Mock
    private Context context;

    @Mock
    private FilterChain filterChain;

    @Mock
    private Session session;

    @Mock
    private NinjaDefault ninjaDefault;

    private AuthenticityFilter authenticityFilter;

    @BeforeEach
    void init() {
        authenticityFilter = new AuthenticityFilter(ninjaDefault);
    }

    @Test
    void requestWithTheWrongTokenIsForbidden() {
        submitToken("foo", "bar");

        verify(ninjaDefault).getForbiddenResult(context);
        verifyNoInteractions(filterChain);
    }

    @Test
    void requestWithTheSessionTokenPasses() {
        submitToken("foo", "foo");

        verify(filterChain).next(context);
    }

    private void submitToken(String submittedToken, String sessionToken) {
        when(context.getParameter(NinjaConstant.AUTHENTICITY_TOKEN)).thenReturn(submittedToken);
        when(context.getSession()).thenReturn(session);
        when(session.getAuthenticityToken()).thenReturn(sessionToken);

        authenticityFilter.filter(filterChain, context);
    }

}
