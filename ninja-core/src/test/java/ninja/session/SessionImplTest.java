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
import ninja.utils.Clock;
import ninja.utils.CookieEncryption;
import ninja.utils.Crypto;
import ninja.utils.NinjaConstant;
import ninja.utils.NinjaProperties;
import ninja.utils.SecretGenerator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.Parameter;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.Mockito;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.equalTo;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ParameterizedClass(name = "encrypted = {0}")
@ValueSource(booleans = {false, true})
@ExtendWith(MockitoExtension.class)
class SessionImplTest {
    @Mock
    private Context context;

    @Captor
    private ArgumentCaptor<Cookie> cookieCaptor;

    private Crypto crypto;
    private CookieEncryption encryption;

    @Mock
    NinjaProperties ninjaProperties;

    @Mock
    Clock clock;

    @Parameter
    boolean encrypted;

    @BeforeEach
    void setUp() {
        lenient().when(ninjaProperties.getInteger(NinjaConstant.sessionExpireTimeInSeconds)).thenReturn(10000);
        lenient().when(ninjaProperties.getBooleanWithDefault(NinjaConstant.sessionSendOnlyIfChanged, true)).thenReturn(true);
        lenient().when(ninjaProperties.getBooleanWithDefault(NinjaConstant.sessionTransferredOverHttpsOnly, true)).thenReturn(true);
        lenient().when(ninjaProperties.getBooleanWithDefault(NinjaConstant.sessionHttpOnly, true)).thenReturn(true);
        when(ninjaProperties.getOrDie(NinjaConstant.applicationSecret)).thenReturn(SecretGenerator.generateSecret());
        lenient().when(ninjaProperties.getOrDie(NinjaConstant.applicationCookiePrefix)).thenReturn("NINJA");
        lenient().when(ninjaProperties.getBooleanWithDefault(NinjaConstant.applicationCookieEncrypted, false)).thenReturn(encrypted);
        lenient().when(clock.currentTimeMillis()).thenReturn(System.currentTimeMillis());

        encryption = new CookieEncryption(ninjaProperties);
        crypto = new Crypto(ninjaProperties);
    }

    @Test
    void sessionDoesNotGetWrittenToResponseWhenEmptyAndOnlySentWhenChanged() {
        Session sessionCookie =
            createNewSession();

        sessionCookie.init(context);

        // put nothing => empty session will not be sent as we send only changed
        // stuff...
        sessionCookie.save(context);

        // no cookie should be set as the flash scope is empty...:
        verify(context, never()).addCookie(any(Cookie.class));
    }

    @Test
    void sessionCookieSettingWorks() {
        Session sessionCookie = createNewSession();

        sessionCookie.init(context);

        sessionCookie.put("hello", "session!");

        // put nothing => intentionally to check if no session cookie will be
        // saved
        sessionCookie.save(context);

        // a cookie will be set
        verify(context).addCookie(cookieCaptor.capture());

        // verify some stuff on the set cookie
        assertEquals("NINJA_SESSION", cookieCaptor.getValue().getName());

        // assert some stuff...
        // Make sure that sign is valid:
        String cookieString = cookieCaptor.getValue().getValue();

        String cookieFromSign = cookieString.substring(cookieString.indexOf("-") + 1);

        String computedSign = crypto.signHmacSha1(cookieFromSign);

        assertEquals(computedSign, cookieString.substring(0, cookieString.indexOf("-")));

        if (encrypted) {
            cookieFromSign = encryption.decrypt(cookieFromSign);
        }
        // Make sure that cookie contains timestamp
        assertTrue(cookieFromSign.contains(Session.TIMESTAMP_KEY));
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void secureFlagFollowsTheConfiguration(boolean httpsOnly) {
        lenient().when(ninjaProperties.getBooleanWithDefault(NinjaConstant.sessionTransferredOverHttpsOnly, true)).thenReturn(httpsOnly);

        assertEquals(httpsOnly, savedSessionCookie().isSecure());
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void httpOnlyFlagFollowsTheConfiguration(boolean httpOnly) {
        lenient().when(ninjaProperties.getBooleanWithDefault(NinjaConstant.sessionHttpOnly, true)).thenReturn(httpOnly);

        assertEquals(httpOnly, savedSessionCookie().isHttpOnly());
    }

    @ParameterizedTest(name = "[{0}] gives {1}")
    @CsvSource(textBlock = """
            # not configured
            ,           LAX
            ' strict ', STRICT
            '  ',       LAX
            Off,
            """)
    void sameSiteFollowsTheConfiguration(String configured, Cookie.SameSite expected) {
        lenient().when(ninjaProperties.get(NinjaConstant.sessionSameSite)).thenReturn(configured);

        assertEquals(expected, savedSessionCookie().getSameSite());
    }

    @Test
    void clearedSessionCookieKeepsSameSite() {
        when(context.hasCookie("NINJA_SESSION")).thenReturn(true);
        Session sessionCookie = createNewSession();
        sessionCookie.init(context);
        sessionCookie.clear();

        sessionCookie.save(context);

        verify(context).addCookie(cookieCaptor.capture());
        assertEquals(0, cookieCaptor.getValue().getMaxAge());
        assertEquals(Cookie.SameSite.LAX, cookieCaptor.getValue().getSameSite());
    }

    @Test
    void unknownSameSiteValueIsRejected() {
        when(ninjaProperties.get(NinjaConstant.sessionSameSite)).thenReturn("Laxx");

        assertThrows(IllegalArgumentException.class, () -> createNewSession());
    }

    private Cookie savedSessionCookie() {
        Session sessionCookie = createNewSession();
        sessionCookie.init(context);
        sessionCookie.put("hello", "session!");
        sessionCookie.save(context);
        verify(context).addCookie(cookieCaptor.capture());
        return cookieCaptor.getValue();
    }

    @Test
    void cookieSavingAndInitingWorks() {
        Session sessionCookie = createNewSession();

        sessionCookie.init(context);

        sessionCookie.put("key1", "value1");
        sessionCookie.put("key2", "value2");
        sessionCookie.put("key3", "value3");

        // put nothing => intentionally to check if no session cookie will be
        // saved
        sessionCookie.save(context);

        // a cookie will be set
        verify(context).addCookie(cookieCaptor.capture());

        // now we simulate a new request => the session storage will generate a
        // new cookie:
        Cookie newSessionCookie = Cookie.builder(
                cookieCaptor.getValue().getName(),
                cookieCaptor.getValue().getValue()).build();

        // that will be returned by the httprequest...
        when(context.getCookie(cookieCaptor.getValue().getName())).thenReturn(
                newSessionCookie);

        // init new session from that cookie:
        Session sessionCookie2 = createNewSession();

        sessionCookie2.init(context);

        assertEquals("value1", sessionCookie2.get("key1"));
        assertEquals("value2", sessionCookie2.get("key2"));
        assertEquals("value3", sessionCookie2.get("key3"));
    }

    @Test
    void correctMethodOfNinjaPropertiesIsUsedSoThatStuffBreaksWhenPropertyIsAbsent() {
        // we did not set the cookie prefix
        when(ninjaProperties.getOrDie(NinjaConstant.applicationCookiePrefix))
                .thenReturn(null);

        // stuff must break => ...
        Session sessionCookie = createNewSession();

        verify(ninjaProperties).getOrDie(NinjaConstant.applicationCookiePrefix);
    }

    @Test
    void sessionCookieDelete() {
        Session sessionCookie = createNewSession();
        sessionCookie.init(context);
        final String key = "mykey";
        final String value = "myvalue";
        sessionCookie.put(key, value);

        // value should have been set:
        assertEquals(value, sessionCookie.get(key));

        // value should be returned when removing:
        assertEquals(value, sessionCookie.remove(key));

        // after removing, value should not be there anymore:
        assertNull(sessionCookie.get(key));
    }

    @Test
    void getAuthenticityTokenWorks() {
        Session sessionCookie = createNewSession();

        sessionCookie.init(context);

        String authenticityToken = sessionCookie.getAuthenticityToken();

        String cookieValueWithoutSign = captureFinalCookie(sessionCookie);

        //verify that the authenticity token is set
        assertTrue(cookieValueWithoutSign.contains(Session.AUTHENTICITY_KEY + "=" + authenticityToken));
        // also make sure the timestamp is there:
        assertTrue(cookieValueWithoutSign.contains(Session.TIMESTAMP_KEY));
    }

    @Test
    void getIdTokenWorks() {
        Session sessionCookie = createNewSession();

        sessionCookie.init(context);

        String idToken = sessionCookie.getId();

        String valueWithoutSign = captureFinalCookie(sessionCookie);
        //verify that the id token is set:
        assertTrue(valueWithoutSign.contains(Session.ID_KEY + "=" + idToken));
        // also make sure the timestamp is there:
        assertTrue(valueWithoutSign.contains(Session.TIMESTAMP_KEY));
    }

    @Test
    void cookieUsesContextPath() {
        Mockito.when(context.getContextPath()).thenReturn("/my_context");
        Session sessionCookie = createNewSession();
        sessionCookie.init(context);
        sessionCookie.put("anykey", "anyvalue");

        sessionCookie.save(context);

        verify(context).addCookie(cookieCaptor.capture());
        Cookie cookie = cookieCaptor.getValue();
        assertThat(cookie.getPath(), equalTo("/my_context/"));
    }

    @Test
    void expiryTime() {
        // 1. Check that session is still saved when expiry time is set

        Session sessionCookie1 = createNewSession();
        sessionCookie1.init(context);

        sessionCookie1.put("a", "2");

        sessionCookie1.setExpiryTime(10 * 1000L);

        assertThat(sessionCookie1.get("a"), equalTo("2"));

        sessionCookie1.save(context);

        Session sessionCookie2 = roundTrip(sessionCookie1);

        assertThat(sessionCookie2.get("a"), equalTo("2"));

        // 2. Check that session is invalidated when past the expiry time

        // Set the current time past when it is called.
        when(clock.currentTimeMillis()).thenReturn(System.currentTimeMillis() + 11 * 1000L);

        Session sessionCookie3 = roundTrip(sessionCookie2);

        assertNull(sessionCookie3.get("a"));
    }

    @Test
    void expiryTimeRoundTrip() {
        // Round trip the session cookie with an expiry time in the future
        // Then remove the expiration time to make sure it is still valid
        when(
            ninjaProperties.getInteger(NinjaConstant.sessionExpireTimeInSeconds))
            .thenReturn(null);

        Session sessionCookie1 = createNewSession();
        sessionCookie1.init(context);

        sessionCookie1.put("a", "2");

        sessionCookie1.setExpiryTime(10 * 1000L);

        assertThat(sessionCookie1.get("a"), equalTo("2"));

        Session sessionCookie2 = roundTrip(sessionCookie1);

        assertThat(sessionCookie2.get("a"), equalTo("2"));

        assertThat(sessionCookie2.get(Session.EXPIRY_TIME_KEY), equalTo("10000"));

        sessionCookie2.setExpiryTime(null);

        Session sessionCookie3 = roundTrip(sessionCookie2);

        assertNull(sessionCookie3.get(Session.EXPIRY_TIME_KEY));
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = "domain.com")
    void cookieUsesTheApplicationDomain(String domain) {
        lenient().when(ninjaProperties.get(NinjaConstant.applicationCookieDomain)).thenReturn(domain);

        Session sessionCookie = createNewSession();
        sessionCookie.init(context);
        sessionCookie.put("anykey", "anyvalue");

        sessionCookie.save(context);

        verify(context).addCookie(cookieCaptor.capture());
        assertEquals(domain, cookieCaptor.getValue().getDomain());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = "domain.com")
    void clearingTheSessionExpiresItsCookie(String domain) {
        lenient().when(ninjaProperties.get(NinjaConstant.applicationCookieDomain)).thenReturn(domain);
        Session sessionCookie = createNewSession();
        sessionCookie.init(context);
        sessionCookie.put("anykey", "anyvalue");
        Session sessionCookieWithValues = roundTrip(sessionCookie);

        sessionCookieWithValues.clear();
        when(context.hasCookie("NINJA_SESSION")).thenReturn(true);

        assertThat(captureFinalCookie(sessionCookieWithValues), not(containsString("anykey")));
        assertEquals(domain, cookieCaptor.getValue().getDomain());
        assertEquals(0, cookieCaptor.getValue().getMaxAge());
    }

    @Test
    void changingTheSecretClearsOnlyAnEncryptedSession() {
        Session session = createNewSession();
        session.init(context);
        session.put("key", "value");
        session.save(context);
        verify(context).addCookie(cookieCaptor.capture());
        assertEquals("value", session.get("key"));
        when(context.getCookie("NINJA_SESSION")).thenReturn(cookieCaptor.getValue());

        Session sameSecret = createNewSession();
        sameSecret.init(context);
        assertEquals("value", sameSecret.get("key"));

        lenient().when(ninjaProperties.getOrDie(NinjaConstant.applicationSecret)).thenReturn(SecretGenerator.generateSecret());
        encryption = new CookieEncryption(ninjaProperties);

        // the signature still uses the old secret, so only decryption can fail here
        Session otherSecret = createNewSession();
        otherSecret.init(context);
        assertEquals(encrypted, otherSecret.isEmpty());
    }

    private Session roundTrip(Session sessionCookie1) {
        sessionCookie1.save(context);

        // Get the cookie ...
        verify(context, atLeastOnce()).addCookie(cookieCaptor.capture());

        when(context.getCookie("NINJA_SESSION")).thenReturn(cookieCaptor.getValue());

        // ... and roundtrip it into an new session
        Session sessionCookie2 = createNewSession();
        sessionCookie2.init(context);
        return sessionCookie2;
    }

    private Session createNewSession() {
        return new SessionImpl(crypto, encryption, ninjaProperties, clock);
    }

    private String captureFinalCookie(Session sessionCookie) {
        sessionCookie.save(context);

        // SessionImpl should set the cookie
        verify(context, atLeastOnce()).addCookie(cookieCaptor.capture());

        String cookieValue = cookieCaptor.getValue().getValue();
        String cookieValueWithoutSign = cookieValue.substring(cookieValue.indexOf("-") + 1);

        if (encrypted) {
            cookieValueWithoutSign = encryption.decrypt(cookieValueWithoutSign);
        }

        return cookieValueWithoutSign;
    }
}
