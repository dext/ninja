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

import java.util.stream.Stream;
import ninja.Cookie;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Named.named;

class ServletCookieHelperTest {
    // 2026-12-05T10:00:00Z
    private static final long NOW = 1796464800000L;

    @Test
    void setCookieHeaderCarriesEveryAttribute() {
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
    void deletedCookieExpiresAtEpoch() {
        Cookie cookie = Cookie.builder("NINJA_SESSION", "").setMaxAge(0).setSameSite(Cookie.SameSite.LAX).build();

        assertEquals("NINJA_SESSION=; Path=/; Expires=Thu, 01-Jan-1970 00:00:00 GMT; Max-Age=0; SameSite=Lax",
                ServletCookieHelper.toSetCookieHeader(cookie, NOW));
    }

    @Test
    void browserSessionCookieHasNoExpiry() {
        Cookie cookie = Cookie.builder("NINJA_SESSION", "v").setSameSite(Cookie.SameSite.NONE).setSecure(true).build();

        assertEquals("NINJA_SESSION=v; Path=/; Secure; SameSite=None",
                ServletCookieHelper.toSetCookieHeader(cookie, NOW));
    }

    @ParameterizedTest
    @MethodSource
    void injectionIsRejected(Cookie.Builder builder) {
        Cookie cookie = builder.setSameSite(Cookie.SameSite.LAX).build();

        assertThrows(IllegalArgumentException.class, () -> ServletCookieHelper.toSetCookieHeader(cookie, NOW));
    }

    static Stream<Named<Cookie.Builder>> injectionIsRejected() {
        return Stream.of(
                named("header in the value", Cookie.builder("c", "v\r\nSet-Cookie: evil=1")),
                named("attribute in the value", Cookie.builder("c", "v; SameSite=None")),
                named("separator in the name", Cookie.builder("a=b", "v")),
                named("header in the domain", Cookie.builder("c", "v").setDomain("a.com\r\nX: y")),
                named("attribute in the path", Cookie.builder("c", "v").setPath("/; Domain=evil.com")));
    }

    @Test
    void emptyPathAndDomainAreLeftOut() {
        Cookie cookie = Cookie.builder("c", "v").setPath("").setDomain("").setSameSite(Cookie.SameSite.LAX).build();

        assertEquals("c=v; SameSite=Lax", ServletCookieHelper.toSetCookieHeader(cookie, NOW));
    }
}
