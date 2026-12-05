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

package ninja.servlet;

import static org.junit.Assert.assertEquals;

import ninja.Cookie;

import org.junit.Test;

public class ServletCookieHelperTest {
    // 2026-12-05T10:00:00Z
    private static final long NOW = 1796464800000L;

    @Test
    public void setCookieHeaderCarriesEveryAttribute() {
        Cookie cookie = Cookie.builder("NINJA_SESSION", "abc-___TS=1&user=a%40b+c/d")
                .setComment("dropped")
                .setDomain(".example.com")
                .setPath("/app/")
                .setMaxAge(3600)
                .setSecure(true)
                .setHttpOnly(true)
                .setSameSite(Cookie.SameSite.STRICT)
                .build();

        assertEquals("NINJA_SESSION=abc-___TS=1&user=a%40b+c/d; Path=/app/; Domain=.example.com;"
                + " Expires=Sat, 05-Dec-2026 11:00:00 GMT; Max-Age=3600; Secure; HttpOnly; SameSite=Strict",
                ServletCookieHelper.toSetCookieHeader(cookie, NOW));
    }

    @Test
    public void deletedCookieExpiresAtEpoch() {
        Cookie cookie = Cookie.builder("NINJA_SESSION", "").setMaxAge(0).setSameSite(Cookie.SameSite.LAX).build();

        assertEquals("NINJA_SESSION=; Path=/; Expires=Thu, 01-Jan-1970 00:00:00 GMT; Max-Age=0; SameSite=Lax",
                ServletCookieHelper.toSetCookieHeader(cookie, NOW));
    }

    @Test
    public void browserSessionCookieHasNoExpiry() {
        Cookie cookie = Cookie.builder("NINJA_SESSION", "v").setSameSite(Cookie.SameSite.NONE).setSecure(true).build();

        assertEquals("NINJA_SESSION=v; Path=/; Secure; SameSite=None",
                ServletCookieHelper.toSetCookieHeader(cookie, NOW));
    }

    @Test(expected = IllegalArgumentException.class)
    public void headerInjectionInValueIsRejected() {
        Cookie cookie = Cookie.builder("c", "v\r\nSet-Cookie: evil=1").setSameSite(Cookie.SameSite.LAX).build();

        ServletCookieHelper.toSetCookieHeader(cookie, NOW);
    }

    @Test(expected = IllegalArgumentException.class)
    public void attributeInjectionInValueIsRejected() {
        Cookie cookie = Cookie.builder("c", "v; SameSite=None").setSameSite(Cookie.SameSite.LAX).build();

        ServletCookieHelper.toSetCookieHeader(cookie, NOW);
    }

    @Test(expected = IllegalArgumentException.class)
    public void separatorInNameIsRejected() {
        Cookie cookie = Cookie.builder("a=b", "v").setSameSite(Cookie.SameSite.LAX).build();

        ServletCookieHelper.toSetCookieHeader(cookie, NOW);
    }

    @Test
    public void emptyPathAndDomainAreLeftOut() {
        Cookie cookie = Cookie.builder("c", "v").setPath("").setDomain("").setSameSite(Cookie.SameSite.LAX).build();

        assertEquals("c=v; SameSite=Lax", ServletCookieHelper.toSetCookieHeader(cookie, NOW));
    }

    @Test(expected = IllegalArgumentException.class)
    public void attributeInjectionInDomainIsRejected() {
        Cookie cookie = Cookie.builder("c", "v").setDomain("a.com\r\nX: y").setSameSite(Cookie.SameSite.LAX).build();

        ServletCookieHelper.toSetCookieHeader(cookie, NOW);
    }

    @Test(expected = IllegalArgumentException.class)
    public void attributeInjectionInPathIsRejected() {
        Cookie cookie = Cookie.builder("c", "v").setPath("/; Domain=evil.com").setSameSite(Cookie.SameSite.LAX).build();

        ServletCookieHelper.toSetCookieHeader(cookie, NOW);
    }
}
