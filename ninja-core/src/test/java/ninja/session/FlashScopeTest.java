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

package ninja.session;

import ninja.Context;
import ninja.Cookie;
import ninja.utils.NinjaConstant;
import ninja.utils.NinjaProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FlashScopeTest {
    @Mock
    private Context context;

    @Captor
    private ArgumentCaptor<Cookie> cookieCaptor;

    @Mock
    private NinjaProperties ninjaProperties;

    @BeforeEach
    void setUp() {
        when(ninjaProperties.getOrDie(NinjaConstant.applicationCookiePrefix))
                .thenReturn("NINJA");
    }

    @Test
    void flashScopeDoesNothingWhenFlashCookieEmpty() {
        FlashScopeImpl flashCookie = new FlashScopeImpl(ninjaProperties);

        flashCookie.init(context);

        // put nothing => intentionally to check if no flash cookie will be
        // saved
        flashCookie.save(context);

        // no cookie should be set as the flash scope is empty...:
        verify(context, never()).addCookie(any(Cookie.class));
    }

    @Test
    void flashCookieSettingWorks() {
        FlashScopeImpl flashCookie = new FlashScopeImpl(ninjaProperties);

        flashCookie.init(context);

        flashCookie.put("hello", "flashScope");

        // put nothing => intentionally to check if no flash cookie will be
        // saved
        flashCookie.save(context);

        // a cookie will be set => hello:flashScope
        verify(context).addCookie(cookieCaptor.capture());

        // verify some stuff on the set cookie
        assertEquals("NINJA_FLASH", cookieCaptor.getValue().getName());
        assertEquals("hello=flashScope", cookieCaptor.getValue().getValue());
        assertEquals(-1, cookieCaptor.getValue().getMaxAge());

        assertEquals(1, flashCookie.getCurrentFlashCookieData().size());
        assertEquals(1, flashCookie.getOutgoingFlashCookieData().size());
    }

    @Test
    void flashCookieWorksAndIsActiveOnlyOneTime() {
        Cookie cookie = Cookie.builder("NINJA_FLASH",
                "hello=flashScope").build();
        when(context.getCookie("NINJA_FLASH")).thenReturn(cookie);

        FlashScopeImpl flashCookie = new FlashScopeImpl(ninjaProperties);

        flashCookie.init(context);

        // make sure the old cookie gets parsed:
        assertEquals("flashScope", flashCookie.get("hello"));

        flashCookie.put("another message", "is there...");
        flashCookie.put("yet another message", "is there...");

        flashCookie.save(context);

        // a cookie will be set => hello:flashScope
        verify(context).addCookie(cookieCaptor.capture());

        // verify some stuff on the set cookie
        assertEquals("NINJA_FLASH", cookieCaptor.getValue().getName());
        // the new flash messages must be there..
        // but the old has disappeared (flashScope):
        assertEquals(
                "another+message=is+there...&yet+another+message=is+there...",
                cookieCaptor.getValue().getValue());
        assertEquals(3, flashCookie.getCurrentFlashCookieData().size());
        assertEquals(2, flashCookie.getOutgoingFlashCookieData().size());
    }

    @Test
    void flashCookieClearWorks() {
        Cookie cookie = Cookie.builder("NINJA_FLASH",
                "hello=flashScope").build();
        when(context.getCookie("NINJA_FLASH")).thenReturn(cookie);

        FlashScopeImpl flashCookie = new FlashScopeImpl(ninjaProperties);

        flashCookie.init(context);

        // make sure the old cookie gets parsed:
        assertEquals("flashScope", flashCookie.get("hello"));

        flashCookie.put("funny new flash message", "is there...");

        // now test clearCurrentFlashCookieData
        flashCookie.clearCurrentFlashCookieData();

        assertEquals(0, flashCookie.getCurrentFlashCookieData().size());
        assertEquals(1, flashCookie.getOutgoingFlashCookieData().size());
    }

    @Test
    void flashCookieClearOfOutgoingWorks() {
        Cookie cookie = Cookie.builder("NINJA_FLASH",
                "hello=flashScope").build();
        when(context.getCookie("NINJA_FLASH")).thenReturn(cookie);

        FlashScopeImpl flashCookie = new FlashScopeImpl(ninjaProperties);

        flashCookie.init(context);

        // make sure the old cookie gets parsed:
        assertEquals("flashScope", flashCookie.get("hello"));

        flashCookie.put("funny new flash message", "is there...");

        // now test clearCurrentFlashCookieData
        flashCookie.discard();

        assertEquals(2, flashCookie.getCurrentFlashCookieData().size());
        assertEquals(0, flashCookie.getOutgoingFlashCookieData().size());
    }

    @Test
    void flashCookieKeepWorks() {
        Cookie cookie = Cookie.builder("NINJA_FLASH",
                "hello=flashScope").build();
        when(context.getCookie("NINJA_FLASH")).thenReturn(cookie);

        FlashScopeImpl flashCookie = new FlashScopeImpl(ninjaProperties);

        flashCookie.init(context);

        // make sure the old cookie gets parsed:
        assertEquals("flashScope", flashCookie.get("hello"));

        // make sure outgoing is 0
        assertEquals(1, flashCookie.getCurrentFlashCookieData().size());
        assertEquals(0, flashCookie.getOutgoingFlashCookieData().size());

        // now call keep.
        flashCookie.keep();
        // => now both queues must be 1
        assertEquals(1, flashCookie.getCurrentFlashCookieData().size());
        assertEquals(1, flashCookie.getOutgoingFlashCookieData().size());
    }

    @Test
    void correctMethodOfNinjaPropertiesIsUsedSoThatStuffBreaksWhenPropertyIsAbsent() {
        FlashScopeImpl flashCookie = new FlashScopeImpl(ninjaProperties);

        // Make sure that getOrDie has been called. This makes sure we have set
        // a cookie prefix:
        verify(ninjaProperties).getOrDie(NinjaConstant.applicationCookiePrefix);
    }

    @Test
    void cookieUsesContextPath() {
        when(context.getContextPath()).thenReturn("/my_context");
        FlashScope flashScope = new FlashScopeImpl(ninjaProperties);
        flashScope.put("anykey", "anyvalue");
        flashScope.init(context);
        flashScope.save(context);

        verify(context).addCookie(cookieCaptor.capture());
        Cookie cookie = cookieCaptor.getValue();
        assertThat(cookie.getPath(), equalTo("/my_context/"));
    }

    @Test
    void removeClearsBothCurrentAndOutgoing() {
        FlashScope flashScope = new FlashScopeImpl(ninjaProperties);
        flashScope.init(context);
        flashScope.put("anykey", "anyvalue");
        flashScope.remove("anykey");
        flashScope.save(context);

        // cookie will not be created
        verify(context, never()).addCookie(any(Cookie.class));
    }
}
