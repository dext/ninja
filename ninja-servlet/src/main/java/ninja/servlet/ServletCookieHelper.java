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

import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import javax.servlet.http.Cookie;
import javax.validation.constraints.NotNull;

import org.jspecify.annotations.NullMarked;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class ServletCookieHelper {
    private static final Logger log = LoggerFactory
            .getLogger(ServletCookieHelper.class);

    public static Cookie getCookie(String name, Cookie[] cookies) {

        Cookie returnCookie = null;

        if (cookies != null) {

            for (Cookie cookie : cookies) {

                if (cookie.getName().equals(name)) {
                    returnCookie = cookie;
                    break;
                }
            }

        }
        return returnCookie;
    }

    public static String getCookieValue(String name, Cookie[] cookies) {
        Cookie cookie = getCookie(name, cookies);
        if (cookie != null) {
            return cookie.getValue();
        }
        return null;
    }

    public static Cookie convertNinjaCookieToServletCookie(ninja.Cookie cookie) {
        Cookie servletCookie = new Cookie(cookie.getName(), cookie.getValue());
        servletCookie.setMaxAge(cookie.getMaxAge());
        if (cookie.getComment() != null) {
            servletCookie.setComment(cookie.getComment());
        }
        if (cookie.getDomain() != null) {
            servletCookie.setDomain(cookie.getDomain());
        }
        if (cookie.isSecure()) {
            servletCookie.setSecure(true);
        }
        if (cookie.getPath() != null) {
            servletCookie.setPath(cookie.getPath());
        }
        if (cookie.isHttpOnly()) {
            SERVLET_COOKIE_FALLBACK_HANDLER.setHttpOnly(servletCookie);
        }
        return servletCookie;
    }
    
    public static ninja.Cookie convertServletCookieToNinjaCookie(
                                                                 @NotNull Cookie cookie) {
        ninja.Cookie.Builder ninjaCookieBuilder
            = ninja.Cookie.builder(cookie.getName(), cookie.getValue());
        

        ninjaCookieBuilder.setMaxAge(cookie.getMaxAge());
        
        if (cookie.getComment() != null) {
            ninjaCookieBuilder.setComment(cookie.getComment());
        }
        
        if (cookie.getDomain() != null) {
            ninjaCookieBuilder.setDomain(cookie.getDomain());
        }

        ninjaCookieBuilder.setSecure(cookie.getSecure());
        
        if (cookie.getPath() != null) {
            ninjaCookieBuilder.setPath(cookie.getPath());
        }
        
        
        boolean isHttpOnly = SERVLET_COOKIE_FALLBACK_HANDLER.isHttpOnly(cookie);        
        ninjaCookieBuilder.setHttpOnly(isHttpOnly);
        
        
        return ninjaCookieBuilder.build();
    }

    private static final DateTimeFormatter EXPIRES_FORMAT = DateTimeFormatter
            .ofPattern("EEE, dd-MMM-yyyy HH:mm:ss 'GMT'", Locale.US)
            .withZone(ZoneOffset.UTC);

    private static final String COOKIE_NAME_SEPARATORS = "()<>@,;:\\\"/[]?={}";

    /**
     * Builds a Set-Cookie header value for a cookie that carries a SameSite
     * attribute, which javax.servlet.http.Cookie cannot express. The format
     * is the one Jetty 9.4 writes for a servlet cookie, plus the SameSite
     * attribute: the same attribute order and the same old "dd-MMM-yyyy"
     * Expires date, which browsers accept alongside the rfc1123 date. The
     * comment is dropped, as RFC 6265 has no Comment attribute.
     *
     * @throws IllegalArgumentException if the cookie has no SameSite attribute,
     *         or if its name, value, path or domain contains characters that
     *         are not allowed in a Set-Cookie header
     */
    @NullMarked
    static String toSetCookieHeader(ninja.Cookie cookie, long nowMillis) {
        ninja.Cookie.SameSite sameSite = cookie.getSameSite();
        if (sameSite == null) {
            throw new IllegalArgumentException("Cookie " + cookie.getName() + " has no SameSite attribute");
        }
        String name = cookie.getName();
        String value = cookie.getValue() == null ? "" : cookie.getValue();
        checkCookieName(name);
        checkCookieValue(name, value);

        StringBuilder header = new StringBuilder();
        header.append(name).append('=').append(value);
        if (cookie.getPath() != null && !cookie.getPath().isEmpty()) {
            checkAttributeValue(name, "Path", cookie.getPath());
            header.append("; Path=").append(cookie.getPath());
        }
        if (cookie.getDomain() != null && !cookie.getDomain().isEmpty()) {
            checkAttributeValue(name, "Domain", cookie.getDomain());
            header.append("; Domain=").append(cookie.getDomain());
        }
        if (cookie.getMaxAge() >= 0) {
            long expiresMillis = cookie.getMaxAge() == 0 ? 0L : nowMillis + cookie.getMaxAge() * 1000L;
            header.append("; Expires=").append(EXPIRES_FORMAT.format(Instant.ofEpochMilli(expiresMillis)));
            header.append("; Max-Age=").append(cookie.getMaxAge());
        }
        if (cookie.isSecure()) {
            header.append("; Secure");
        }
        if (cookie.isHttpOnly()) {
            header.append("; HttpOnly");
        }
        header.append("; SameSite=").append(sameSite.getAttributeValue());
        return header.toString();
    }

    @NullMarked
    private static void checkCookieName(String name) {
        if (name.isEmpty()) {
            throw new IllegalArgumentException("Cookie name must not be empty");
        }
        for (int i = 0; i < name.length(); i++) {
            char c = name.charAt(i);
            if (c <= 0x20 || c >= 0x7f || COOKIE_NAME_SEPARATORS.indexOf(c) >= 0) {
                throw new IllegalArgumentException("Invalid character in cookie name " + name);
            }
        }
    }

    /**
     * Allows only the cookie-octet characters of RFC 6265 section 4.1.1.
     */
    @NullMarked
    private static void checkCookieValue(String name, String value) {
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c <= 0x20 || c >= 0x7f || c == '"' || c == ',' || c == ';' || c == '\\') {
                throw new IllegalArgumentException("Invalid character in value of cookie " + name);
            }
        }
    }

    @NullMarked
    private static void checkAttributeValue(String name, String attribute, String value) {
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c < 0x20 || c >= 0x7f || c == ';') {
                throw new IllegalArgumentException("Invalid character in " + attribute + " of cookie " + name);
            }
        }
    }

    public static void setHttpOnly(Cookie cookie) {
        SERVLET_COOKIE_FALLBACK_HANDLER.setHttpOnly(cookie);
    }

    /**
     * HTTP only is only available in Servlet 3 spec.
     */
    private interface ServletCookieFallbackHandler {
        void setHttpOnly(Cookie cookie);
        boolean isHttpOnly(Cookie cookie);
    }

    private static class Servlet3CookieFallbackHandler implements ServletCookieFallbackHandler {
        @Override
        public void setHttpOnly(Cookie cookie) {
            cookie.setHttpOnly(true);
        }
        
        @Override
        public boolean isHttpOnly(Cookie cookie) {
            return cookie.isHttpOnly();
        }
    }

    private static class Servlet25CookieFallbackHandler implements ServletCookieFallbackHandler {
        
        private boolean warningAlreadyPrintedOut = false;
        
        @Override
        public void setHttpOnly(Cookie cookie) {
            printWarning();
        }
        
        @Override
        public boolean isHttpOnly(Cookie cookie) {
            printWarning();
            return false;
        }
        
        private void printWarning() {
            
            //don't pollute log.
            if (!warningAlreadyPrintedOut) {
                
                log.warn("Running inside Servlet 2.5 container. " +
                		"Ignoring HttpSecure and HttpOnly for now.");
                
                warningAlreadyPrintedOut = true;
            }
            
        }
    }

    private static final ServletCookieFallbackHandler SERVLET_COOKIE_FALLBACK_HANDLER;

    static {
        ServletCookieFallbackHandler httpOnlySetter;
        try {
            Cookie.class.getMethod("setHttpOnly", boolean.class);
            httpOnlySetter = new Servlet3CookieFallbackHandler();
        } catch (NoSuchMethodException e) {
            httpOnlySetter = new Servlet25CookieFallbackHandler();
        }
        SERVLET_COOKIE_FALLBACK_HANDLER = httpOnlySetter;
    }

}
