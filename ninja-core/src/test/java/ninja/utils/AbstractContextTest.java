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

package ninja.utils;

import com.google.common.collect.Maps;
import ninja.ContentTypes;
import ninja.Context;
import ninja.Cookie;
import ninja.Result;
import ninja.Results;
import ninja.Route;
import ninja.bodyparser.BodyParserEngine;
import ninja.bodyparser.BodyParserEngineManager;
import ninja.params.ParamParsers;
import ninja.session.FlashScope;
import ninja.session.Session;
import ninja.validation.Validation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashSet;
import java.util.Map;
import java.util.stream.Stream;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.CoreMatchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AbstractContextTest {
    @Mock
    private Session sessionCookie;

    @Mock
    private FlashScope flashCookie;

    @Mock
    private BodyParserEngineManager bodyParserEngineManager;

    @Mock
    private Route route;

    @Mock
    private Validation validation;

    @Mock
    private BodyParserEngine bodyParserEngine;

    @Mock
    private NinjaProperties ninjaProperties;

    private AbstractContextImpl context;

    @BeforeEach
    void setUp() {
        context = spy(new AbstractContextImpl(
                bodyParserEngineManager,
                flashCookie,
                ninjaProperties,
                sessionCookie,
                validation,
                null,
                new ParamParsers(new HashSet<>())));

        context.init("", "/");
    }

    @Test
    void getRemoteAddr() {
        doReturn("1.1.1.1").when(context).getRealRemoteAddr();

        assertThat(context.getRemoteAddr(), is("1.1.1.1"));
    }

    @Test
    void getRemoteAddrIgnoresXForwardHeader() {
        when(ninjaProperties.getBooleanWithDefault(Context.NINJA_PROPERTIES_X_FORWARDED_FOR, false)).thenReturn(Boolean.FALSE);
        doReturn("1.1.1.1").when(context).getRealRemoteAddr();

        assertThat(context.getRemoteAddr(), is("1.1.1.1"));
    }

    @Test
    void getRemoteAddrUsesXForwardHeader() {
        when(ninjaProperties.getBooleanWithDefault(Context.NINJA_PROPERTIES_X_FORWARDED_FOR, false)).thenReturn(Boolean.TRUE);
        doReturn("2.2.2.2").when(context).getHeader(Context.X_FORWARD_HEADER);

        assertThat(context.getRemoteAddr(), is("2.2.2.2"));
    }

    @Test
    void getRemoteAddrParsesXForwardedForIfMoreThanOneHostPresent() {
        when(ninjaProperties.getBooleanWithDefault(Context.NINJA_PROPERTIES_X_FORWARDED_FOR, false)).thenReturn(Boolean.TRUE);
        doReturn("192.168.1.1, 192.168.1.2, 192.168.1.3").when(context).getHeader(Context.X_FORWARD_HEADER);

        //make sure this is correct
        assertThat(context.getRemoteAddr(), is("192.168.1.1"));
    }

    @Test
    void getRemoteAddrUsesFallbackIfXForwardedForIsNotValidInetAddr() {
        when(ninjaProperties.getBooleanWithDefault(Context.NINJA_PROPERTIES_X_FORWARDED_FOR, false)).thenReturn(Boolean.TRUE);
        doReturn("1.1.1.1").when(context).getRealRemoteAddr();
        doReturn("I_AM_NOT_A_VALID_ADDRESS").when(context).getHeader(Context.X_FORWARD_HEADER);

        assertThat(context.getRemoteAddr(), is("1.1.1.1"));
    }

    @Test
    void addCookieViaResult() {
        Cookie cookie0 = Cookie.builder("cookie0", "yum0").setDomain("domain").build();
        Cookie cookie1 = Cookie.builder("cookie1", "yum1").setDomain("domain").build();

        // adding a cookie in the result will eventually trigger addCookie()...
        Result result = Results.html();
        result.addCookie(cookie0);
        result.addCookie(cookie1);

        doNothing().when(context).addCookie(cookie0);
        doNothing().when(context).addCookie(cookie1);

        // finalize the headers => the cookies must be copied over to the servletcookies
        context.finalizeHeaders(result);

        verify(context, times(1)).addCookie(cookie0);
        verify(context, times(1)).addCookie(cookie1);
    }

    @Test
    void unsetCookieAddsCookieWithMaxAgeZero() {
        Cookie cookie = Cookie.builder("cookie", "yummy").setDomain("domain").build();

        ArgumentCaptor<Cookie> argument = ArgumentCaptor.forClass(Cookie.class);

        doNothing().when(context).addCookie(argument.capture());

        context.unsetCookie(cookie);

        assertThat(argument.getValue().getMaxAge(), is(0));
    }

    @Test
    void getPathParameter() {
        //mock a parametermap:
        Map<String, String> parameterMap = Maps.newHashMap();
        parameterMap.put("parameter", "parameter");

        //and return the parameter map when any parameter is called...
        when(route.getPathParametersEncoded(anyString())).thenReturn(parameterMap);

        context.setRoute(route);

        // this parameter is not there and must return null
        assertNull(context.getPathParameter("parameter_not_set"));

        assertEquals("parameter", context.getPathParameter("parameter"));
    }

    @Test
    void getPathParameterDecodingWorks() {
        //mock a parametermap:
        Map<String, String> parameterMap = Maps.newHashMap();
        parameterMap.put("parameter", "blue%2Fred%3Fand+green%E2%82%AC%2f");

        //and return the parameter map when any parameter is called...
        when(route.getPathParametersEncoded(anyString())).thenReturn(parameterMap);

        context.setRoute(route);

        //that is how the above parameter looks decoded correctly:
        assertEquals("blue/red?and+green€/", context.getPathParameter("parameter"));
    }

    @Test
    void getPathParameterAsInteger() {
        //mock a parametermap:
        Map<String, String> parameterMap = Maps.newHashMap();
        parameterMap.put("parameter", "parameter");

        //and return the parameter map when any parameter is called...
        when(route.getPathParametersEncoded(anyString())).thenReturn(parameterMap);

        context.setRoute(route);

        //this will not work and return null
        assertNull(context.getPathParameterAsInteger("parameter"));

        //now set an integer into the parametermap:
        parameterMap.put("parameter", "1");

        //this will work and return 1
        assertEquals(1, context.getPathParameterAsInteger("parameter"));
    }

    @Test
    void getParameterAsInteger() {
        //this will not work and return null
        doReturn(null).when(context).getParameter("key_not_there");
        assertNull(context.getParameterAsInteger("key_not_there"));

        //this will return the default value:
        doReturn(null).when(context).getParameter("key_not_there");
        assertEquals(100, context.getParameterAsInteger("key_not_there", 100));

        //this will work as the value is there...
        doReturn("1").when(context).getParameter("key");
        assertEquals(1, context.getParameterAsInteger("key"));
    }

    @Test
    void getParameterAsReturnsNullForAMissingParameter() {
        doReturn(null).when(context).getParameter("key");

        assertNull(context.getParameterAs("key", Long.class));
    }

    @ParameterizedTest
    @MethodSource
    void getParameterAsConvertsToTheAskedType(String key, String value, Object expected) {
        doReturn(value).when(context).getParameter(key);

        assertEquals(expected, context.getParameterAs(key, expected.getClass()));
    }

    static Stream<Arguments> getParameterAsConvertsToTheAskedType() {
        return Stream.of(
                arguments("key1", "100", 100),
                arguments("key1", "100", 100L),
                arguments("key2", "true", true),
                arguments("key3", "10.1", 10.1f),
                arguments("key4", "x", 'x'));
    }

    @Test
    void finalizeInAbstractContextSavesFlashSessionCookies() {
        Result result = Results.json();

        Cookie cookie = Cookie.builder("TEST", "value").build();

        result.addCookie(cookie);

        doNothing().when(context).addCookie(cookie);

        ResponseStreams streams = context.finalizeHeaders(result);

        // abstract finalizeHeaders does not return anything
        assertThat(streams, is(nullValue()));

        verify(flashCookie, times(1)).save(context);
        verify(sessionCookie, times(1)).save(context);
        verify(context, times(1)).addCookie(cookie);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            application/protobuf;q=1, application/json;q=0.7 | application/protobuf
            application/protobuf;q=0, application/json;q=0.7 | application/json
            text/*;q=0.3, text/html;q=0.7, text/html;level=1, text/html;level=2;q=0.4, */*;q=0.5 | text/html
                                                             | text/html
            ''                                               | text/html
            totally_unknown                                  | totally_unknown
            application/protobuf                             | application/protobuf
            application/json                                 | application/json
            text/html, application/json                      | text/html
            text/html;q=1, application/json;q=0.9            | text/html
            application/xhtml, application/json              | text/html
            application/xhtml;q=1, application/json;q=0.9    | text/html
            text/plain                                       | text/plain
            application/json, text/plain                     | application/json
            text/plain;q=0.5, application/json;q=0.9         | application/json
            # 2021 versions of chrome, samsung, and a few others
            text/html,application/xhtml+xml,application/xml;q=0.9,image/webp,image/apng,*/*;q=0.8,application/signed-exchange;v=b3;q=0.9 | text/html
            """)
    void picksTheContentTypeFromTheAcceptHeader(String accept, String expectedContentType) {
        doReturn(accept).when(context).getHeader("accept");

        assertEquals(expectedContentType, context.getAcceptContentType());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"compress, gzip", "gzip;q=1.0, identity; q=0.5, *;q=0"})
    void getAcceptEncoding(String encoding) {
        doReturn(encoding).when(context).getHeader("accept-encoding");

        assertEquals(encoding, context.getAcceptEncoding());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"de", "da, en-gb;q=0.8, en;q=0.7"})
    void getAcceptLanguage(String language) {
        doReturn(language).when(context).getHeader("accept-language");

        assertEquals(language, context.getAcceptLanguage());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"UTF-8", "iso-8859-5, unicode-1-1;q=0.8"})
    void getAcceptCharset(String charset) {
        doReturn(charset).when(context).getHeader("accept-charset");

        assertEquals(charset, context.getAcceptCharset());
    }

    public static class Dummy {
        String name;
        Long count;
    }

    @ParameterizedTest
    @CsvSource({"application/json; charset=utf-8, application/json", "application/xml, application/xml"})
    void parseBodyUsesTheEngineOfTheContentType(String requestContentType, String engineContentType) {
        Dummy dummy = new Dummy();
        doReturn(requestContentType).when(context).getRequestContentType();
        when(bodyParserEngineManager.getBodyParserEngineForContentType(engineContentType)).thenReturn(bodyParserEngine);
        when(bodyParserEngine.invoke(context, Dummy.class)).thenReturn(dummy);

        assertSame(dummy, context.parseBody(Dummy.class));
    }

    @Test
    void parseBodyPostWorks() {
        doReturn(ContentTypes.APPLICATION_POST_FORM).when(context).getRequestContentType();

        when(bodyParserEngineManager.getBodyParserEngineForContentType(ContentTypes.APPLICATION_POST_FORM)).thenReturn(bodyParserEngine);
        Dummy dummy = new Dummy();
        dummy.name = "post";
        dummy.count = 245L;
        when(bodyParserEngine.invoke(context, Dummy.class)).thenReturn(dummy);

        Dummy o = context.parseBody(Dummy.class);

        verify(bodyParserEngineManager).getBodyParserEngineForContentType(ContentTypes.APPLICATION_POST_FORM);
        assertInstanceOf(Dummy.class, o);
        assertEquals(dummy.name, o.name);
        assertEquals(dummy.count, o.count);
    }

    @Test
    void isJsonWorks() {
        doReturn(ContentTypes.APPLICATION_JSON).when(context).getRequestContentType();

        assertTrue(context.isRequestJson());
    }

    @Test
    void isXmlWorks() {
        doReturn(ContentTypes.APPLICATION_XML).when(context).getRequestContentType();

        assertTrue(context.isRequestXml());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = "application/UNKNOWN")
    void parseBodyReturnsNullForAnUnknownContentType(String contentType) {
        doReturn(contentType).when(context).getRequestContentType();

        assertNull(context.parseBody(Dummy.class));
    }

}
