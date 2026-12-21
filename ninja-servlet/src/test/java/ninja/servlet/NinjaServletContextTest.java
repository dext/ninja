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

import com.google.common.collect.Maps;
import com.google.inject.Injector;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.util.HashSet;
import java.util.Map;
import javax.servlet.ReadListener;
import javax.servlet.ServletContext;
import javax.servlet.ServletInputStream;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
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
import ninja.utils.NinjaConstant;
import ninja.utils.NinjaProperties;
import ninja.utils.ResultHandler;
import ninja.validation.Validation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

// Stubs for one header, parameter or property are lenient, because the context also reads others that are not stubbed.
@ExtendWith(MockitoExtension.class)
class NinjaServletContextTest {
    @Mock
    private Session sessionCookie;

    @Mock
    private FlashScope flashCookie;

    @Mock
    private BodyParserEngineManager bodyParserEngineManager;

    @Mock
    private ServletContext servletContext;

    @Mock
    private HttpServletRequest httpServletRequest;

    @Mock
    private HttpServletResponse httpServletResponse;

    @Mock
    private Route route;

    @Mock
    private ResultHandler resultHandler;

    @Mock
    private Validation validation;

    @Mock
    private BodyParserEngine bodyParserEngine;

    @Mock
    private NinjaProperties ninjaProperties;

    @Mock
    private Injector injector;

    private NinjaServletContext context;

    @BeforeEach
    void setUp() {
        //default setup for httpServlet request.
        //According to servlet spec the following will be returned:
        when(httpServletRequest.getContextPath()).thenReturn("");
        when(httpServletRequest.getRequestURI()).thenReturn("/");

        context = new NinjaServletContext(
                bodyParserEngineManager,
                flashCookie,
                ninjaProperties,
                resultHandler,
                sessionCookie,
                validation,
                injector,
                new ParamParsers(new HashSet<>()));
    }

    private void initContext() {
        context.init(servletContext, httpServletRequest, httpServletResponse);
    }

    private void assertCookieWritten(String expectedValue, int expectedMaxAge) {
        ArgumentCaptor<javax.servlet.http.Cookie> cookieCaptor = ArgumentCaptor.forClass(javax.servlet.http.Cookie.class);
        verify(httpServletResponse).addCookie(cookieCaptor.capture());
        javax.servlet.http.Cookie cookie = cookieCaptor.getValue();
        assertAll(
                () -> assertEquals("cookie", cookie.getName()),
                () -> assertEquals(expectedValue, cookie.getValue()),
                () -> assertEquals("/", cookie.getPath()),
                () -> assertFalse(cookie.getSecure()),
                () -> assertEquals(expectedMaxAge, cookie.getMaxAge()));
    }

    @Test
    void getRequestUri() {
        when(httpServletRequest.getRequestURI()).thenReturn("/index");

        initContext();

        assertEquals("/index", context.getRequestPath());
    }

    @Test
    void getHostname() {
        lenient().when(httpServletRequest.getHeader("host")).thenReturn("test.com");

        initContext();

        assertEquals("test.com", context.getHostname());
    }

    @Test
    void getRemoteAddrReturnsDefaultRemoteAddr() {
        when(httpServletRequest.getRemoteAddr()).thenReturn("mockedRemoteAddr");

        initContext();

        assertEquals("mockedRemoteAddr", context.getRemoteAddr());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            192.168.1.44                          | 192.168.1.44
            192.168.1.1, 192.168.1.2, 192.168.1.3 | 192.168.1.1
            """)
    void getRemoteAddrParsesXForwardedForIfSetInApplicationConf(String xForwardedFor, String expected) {
        lenient().when(httpServletRequest.getHeader(Context.X_FORWARD_HEADER)).thenReturn(xForwardedFor);
        lenient().when(ninjaProperties.getBooleanWithDefault(Context.NINJA_PROPERTIES_X_FORWARDED_FOR, false)).thenReturn(true);

        initContext();

        assertEquals(expected, context.getRemoteAddr());
    }

    @Test
    void getRemoteAddrUsesFallbackIfXForwardedForIsNotValidInetAddr() {
        when(httpServletRequest.getRemoteAddr()).thenReturn("mockedRemoteAddr");
        lenient().when(httpServletRequest.getHeader(Context.X_FORWARD_HEADER)).thenReturn("I_AM_NOT_A_VALID_ADDRESS");

        lenient().when(ninjaProperties.getBooleanWithDefault(Context.NINJA_PROPERTIES_X_FORWARDED_FOR, false))
                .thenReturn(Boolean.TRUE);

        initContext();

        assertEquals("mockedRemoteAddr", context.getRemoteAddr());
    }

    @Test
    void addCookieViaResult() {
        Cookie cookie = Cookie.builder("cookie", "yum").setDomain("domain").build();
        initContext();

        //generate an arbitrary result:
        Result result = Results.html();
        result.addCookie(cookie);

        //finalize the headers => the cookies must be copied over to the servletcookies
        context.finalizeHeaders(result);

        assertCookieWritten("yum", -1);
    }

    @Test
    void addCookieViaContext() {
        Cookie cookie = Cookie.builder("cookie", "yummy").setDomain("domain").build();
        initContext();
        context.addCookie(cookie);

        //finalize the headers => the cookies must be copied over to the servletcookies
        context.finalizeHeaders(Results.html());

        assertCookieWritten("yummy", -1);
    }

    @Test
    void addCookieWithSameSiteWritesSetCookieHeader() {
        Cookie cookie = Cookie.builder("cookie", "yummy").setHttpOnly(true).setSameSite(Cookie.SameSite.LAX).build();
        initContext();

        context.addCookie(cookie);

        verify(httpServletResponse).addHeader("Set-Cookie", "cookie=yummy; Path=/; HttpOnly; SameSite=Lax");
        verify(httpServletResponse).setHeader("Expires", "Thu, 01 Jan 1970 00:00:00 GMT");
        verify(httpServletResponse, never()).addCookie(any(javax.servlet.http.Cookie.class));
    }

    @Test
    void unsetCookieViaContext() {
        Cookie cookie = Cookie.builder("cookie", "yummy").setDomain("domain").build();
        initContext();
        context.unsetCookie(cookie);

        //finalize the headers => the cookies must be copied over to the servletcookies
        context.finalizeHeaders(Results.html());

        assertCookieWritten("yummy", 0);
    }

    @Test
    void getCookie() {
        javax.servlet.http.Cookie servletCookie1 = new javax.servlet.http.Cookie("contextCookie1", "theValue1");
        javax.servlet.http.Cookie servletCookie2 = new javax.servlet.http.Cookie("contextCookie2", "theValue2");
        javax.servlet.http.Cookie[] servletCookies = {servletCookie1, servletCookie2};

        when(httpServletRequest.getCookies()).thenReturn(servletCookies);

        initContext();

        // negative test:
        ninja.Cookie doesNotExist = context.getCookie("doesNotExist");
        assertNull(doesNotExist);

        // test against cookie that is really there
        ninja.Cookie cookie1 = context.getCookie("contextCookie1");

        assertEquals("contextCookie1", cookie1.getName());
        assertEquals("theValue1", cookie1.getValue());

        // test 2 against cookie that is really there
        ninja.Cookie cookie2 = context.getCookie("contextCookie2");

        assertEquals("contextCookie2", cookie2.getName());
        assertEquals("theValue2", cookie2.getValue());
    }

    @Test
    void hasCookie() {
        javax.servlet.http.Cookie servletCookie1 = new javax.servlet.http.Cookie("contextCookie1", "theValue1");
        javax.servlet.http.Cookie servletCookie2 = new javax.servlet.http.Cookie("contextCookie2", "theValue2");
        javax.servlet.http.Cookie[] servletCookies = {servletCookie1, servletCookie2};

        when(httpServletRequest.getCookies()).thenReturn(servletCookies);

        initContext();

        // negative test:
        assertFalse(context.hasCookie("doesNotExist"));

        // test against cookie that is really there
        assertTrue(context.hasCookie("contextCookie1"));

        // test 2 against cookie that is really there
        assertTrue(context.hasCookie("contextCookie2"));
    }

    @Test
    void getCookies() {
        javax.servlet.http.Cookie servletCookie1 = new javax.servlet.http.Cookie("contextCookie1", "theValue");
        javax.servlet.http.Cookie servletCookie2 = new javax.servlet.http.Cookie("contextCookie2", "theValue");
        javax.servlet.http.Cookie[] servletCookiesEmpty = {};
        javax.servlet.http.Cookie[] servletCookies = {servletCookie1, servletCookie2};

        when(httpServletRequest.getCookies()).thenReturn(servletCookiesEmpty);

        initContext();

        //test when there are no cookies.
        assertEquals(0, context.getCookies().size());

        // now return some cookies:
        when(httpServletRequest.getCookies()).thenReturn(servletCookies);

        assertEquals(2, context.getCookies().size());
    }

    @Test
    void getPathParameter() {
        initContext();

        //mock a parametermap:
        Map<String, String> parameterMap = Maps.newHashMap();
        parameterMap.put("parameter", "parameter");

        when(route.getPathParametersEncoded(anyString())).thenReturn(parameterMap);

        context.setRoute(route);

        //this parameter is not there and must return null
        assertNull(context.getPathParameter("parameter_not_set"));

        assertEquals("parameter", context.getPathParameter("parameter"));
    }

    @Test
    void getPathParameterDecodingWorks() {
        initContext();

        //mock a parametermap:
        Map<String, String> parameterMap = Maps.newHashMap();
        parameterMap.put("parameter", "blue%2Fred%3Fand+green%E2%82%AC%2f");

        when(route.getPathParametersEncoded(anyString())).thenReturn(parameterMap);

        context.setRoute(route);

        //that is how the above parameter looks decoded correctly:
        assertEquals("blue/red?and+green€/", context.getPathParameter("parameter"));
    }

    @Test
    void getPathParameterAsInteger() {
        initContext();

        //mock a parametermap:
        Map<String, String> parameterMap = Maps.newHashMap();
        parameterMap.put("parameter", "parameter");

        when(route.getPathParametersEncoded(anyString())).thenReturn(parameterMap);

        context.setRoute(route);

        //this will not work and return null
        assertNull(context.getPathParameterAsInteger("parameter"));

        //now set an integer into the parametermap:
        parameterMap.put("parameter", "1");

        //this will work and return 1
        assertEquals(Integer.valueOf(1), context.getPathParameterAsInteger("parameter"));
    }

    @Test
    void getParameter() {
        initContext();

        lenient().when(httpServletRequest.getParameter("key")).thenReturn("value");

        //this will not work and return null
        assertNull(context.getParameter("key_not_there"));

        //this will return the default value:
        assertEquals("defaultValue", context.getParameter("key_not_there", "defaultValue"));

        //this will work as the value is there...
        assertEquals("value", context.getParameter("key"));
    }

    @Test
    void getParameterAsInteger() {
        initContext();

        lenient().when(httpServletRequest.getParameter("key")).thenReturn("1");

        //this will not work and return null
        assertNull(context.getParameterAsInteger("key_not_there"));

        //this will return the default value:
        assertEquals(Integer.valueOf(100), context.getParameterAsInteger("key_not_there", 100));

        //this will work as the value is there...
        assertEquals(Integer.valueOf(1), context.getParameterAsInteger("key"));
    }

    @Test
    void getParameterAs() {
        initContext();

        lenient().when(httpServletRequest.getParameter("key1")).thenReturn("100");
        lenient().when(httpServletRequest.getParameter("key2")).thenReturn("true");
        lenient().when(httpServletRequest.getParameter("key3")).thenReturn("10.1");
        lenient().when(httpServletRequest.getParameter("key4")).thenReturn("x");

        //this will not work and return null
        assertNull(context.getParameterAs("key", Long.class));

        assertEquals(Integer.valueOf(100), context.getParameterAs("key1", Integer.class));
        assertEquals(Long.valueOf(100), context.getParameterAs("key1", Long.class));
        assertEquals(Boolean.TRUE, context.getParameterAs("key2", Boolean.class));
        assertEquals(Float.valueOf(10.1f), context.getParameterAs("key3", Float.class));
        assertEquals(Character.valueOf('x'), context.getParameterAs("key4", Character.class));
    }

    @Test
    void getRequestParameterString() {
        when(httpServletRequest.getContextPath()).thenReturn("/");

        when(httpServletRequest.getQueryString()).thenReturn("key=private&hash=%93%af%f2%3b");

        initContext();

        assertEquals("key=private&hash=%93%af%f2%3b", context.getRequestParameterString());
    }

    @Test
    void contentTypeGetsConvertedProperlyUponFinalize() {
        initContext();

        //this must be Content-Type: application/json; encoding=utf-8
        Result result = Results.json();

        context.finalizeHeaders(result);

        verify(httpServletResponse).setCharacterEncoding(result.getCharset());
        verify(httpServletResponse).setContentType(result.getContentType());
    }

    @Test
    void contentTypeWithNullEncodingGetsConvertedProperlyUponFinalize() {
        initContext();

        //this must be Content-Type: application/json; encoding=utf-8
        Result result = Results.json();
        //force a characterset that is not there. Stupid but tests that its working.
        result.charset(null);

        context.finalizeHeaders(result);

        //make sure utf-8 is used under all circumstances:
        verify(httpServletResponse).setCharacterEncoding(NinjaConstant.UTF_8);
    }

    @Test
    void getRequestPathWorksAsExpectedWithContext() {
        when(httpServletRequest.getContextPath()).thenReturn("/my/funky/prefix");

        when(httpServletRequest.getRequestURI()).thenReturn("/my/funky/prefix/myapp/is/here");

        initContext();

        assertEquals("/myapp/is/here", context.getRequestPath());
    }

    @Test
    void getRequestPathWorksAsExpectedWithOutContext() {
        // we got not context.
        // according to spec it will return an empty string
        when(httpServletRequest.getContextPath()).thenReturn("");
        when(httpServletRequest.getRequestURI()).thenReturn("/index");
        when(httpServletRequest.getRequestURI()).thenReturn("/myapp/is/here");

        initContext();

        assertEquals("/myapp/is/here", context.getRequestPath());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"text/html", "text/html; charset=UTF-8"})
    void getRequestContentType(String contentType) {
        when(httpServletRequest.getContentType()).thenReturn(contentType);
        initContext();

        assertEquals(contentType, context.getRequestContentType());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
                                                             | text/html
            ''                                               | text/html
            totally_unknown                                  | totally_unknown
            application/protobuf                             | application/protobuf
            application/protobuf;q=1, application/json;q=0.7 | application/protobuf
            application/json                                 | application/json
            application/json, text/plain                     | application/json
            application/json;q=0.9, text/plain;q=0.5         | application/json
            text/html, application/json                      | text/html
            text/html;q=1, application/json;q=0.9            | text/html
            application/xhtml, application/json              | text/html
            application/xhtml;q=1, application/json;q=0.9    | text/html
            text/plain                                       | text/plain
            text/*;q=0.3, text/html;q=0.7, text/html;level=1, text/html;level=2;q=0.4, */*;q=0.5 | text/html
            """)
    void getAcceptContentType(String accept, String expectedContentType) {
        lenient().when(httpServletRequest.getHeader("accept")).thenReturn(accept);
        initContext();

        assertEquals(expectedContentType, context.getAcceptContentType());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"compress, gzip", "gzip;q=1.0, identity; q=0.5, *;q=0"})
    void getAcceptEncoding(String encoding) {
        lenient().when(httpServletRequest.getHeader("accept-encoding")).thenReturn(encoding);
        initContext();

        assertEquals(encoding, context.getAcceptEncoding());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"de", "da, en-gb;q=0.8, en;q=0.7"})
    void getAcceptLanguage(String language) {
        lenient().when(httpServletRequest.getHeader("accept-language")).thenReturn(language);
        initContext();

        assertEquals(language, context.getAcceptLanguage());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"UTF-8", "iso-8859-5, unicode-1-1;q=0.8"})
    void getAcceptCharset(String charset) {
        lenient().when(httpServletRequest.getHeader("accept-charset")).thenReturn(charset);
        initContext();

        assertEquals(charset, context.getAcceptCharset());
    }

    @ParameterizedTest
    @CsvSource({"application/json; charset=utf-8, application/json", "application/xml, application/xml"})
    void parseBodyUsesTheEngineOfTheContentType(String requestContentType, String engineContentType) {
        Dummy dummy = new Dummy();
        when(httpServletRequest.getContentType()).thenReturn(requestContentType);
        initContext();
        when(bodyParserEngineManager.getBodyParserEngineForContentType(engineContentType)).thenReturn(bodyParserEngine);
        when(bodyParserEngine.invoke(context, Dummy.class)).thenReturn(dummy);

        assertSame(dummy, context.parseBody(Dummy.class));
    }
    @Test
    void parseBodyPostWorks() {
        when(httpServletRequest.getContentType()).thenReturn(ContentTypes.APPLICATION_POST_FORM);

        initContext();

        when(bodyParserEngineManager.getBodyParserEngineForContentType(ContentTypes.APPLICATION_POST_FORM)).thenReturn(bodyParserEngine);
        Dummy dummy = new Dummy();
        dummy.name = "post";
        dummy.count = 245L;
        when(bodyParserEngine.invoke(context, Dummy.class)).thenReturn(dummy);

        Dummy o = context.parseBody(Dummy.class);

        verify(bodyParserEngineManager).getBodyParserEngineForContentType(ContentTypes.APPLICATION_POST_FORM);
        assertSame(dummy, o);
    }

    /**
     * Test for isJson
     */
    @Test
    void isJsonWorks() {
        when(httpServletRequest.getContentType()).thenReturn(ContentTypes.APPLICATION_JSON);

        initContext();

        assertTrue(context.isRequestJson());
    }

    /**
     * Test is isXml
     */
    @Test
    void isXmlWorks() {
        when(httpServletRequest.getContentType()).thenReturn(ContentTypes.APPLICATION_XML);

        initContext();

        assertTrue(context.isRequestXml());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = "application/UNKNOWN")
    void parseBodyReturnsNullForAnUnknownContentType(String contentType) {
        when(httpServletRequest.getContentType()).thenReturn(contentType);
        initContext();

        assertNull(context.parseBody(Dummy.class));
    }

    // Dummy class used for parseBody tests.
    class Dummy {
       public String name;
       public Long count;
    }

    /**
     * Make sure the correct character encoding is set after init.
     */
    @Test
    void initEnforcingOfCorrectEncoding() throws Exception {
        initContext();

        //this proofs that the encoding has been set:
        verify(httpServletRequest).setCharacterEncoding(NinjaConstant.UTF_8);
    }

    @Test
    void initEnforcingOfEncodingWhenCharsetIsNotTheLastParameter() throws Exception {
        lenient().when(httpServletRequest.getHeader("Content-Type"))
                .thenReturn("multipart/form-data; charset=ISO-8859-1; boundary=httpclient_boundary_312a6424");

        initContext();

        verify(httpServletRequest).setCharacterEncoding("ISO-8859-1");
    }

    /**
     * Make sure the correct character encoding is set before the
     * reader is returned.
     */
    @Test
    void getReaderEnforcingOfCorrectEncoding() throws Exception {
        initContext();

        context.getReader();
      //this proofs that the encoding has been set:
        verify(httpServletRequest).setCharacterEncoding(anyString());
    }

    /**
     * Make sure the correct character encoding is set before the
     * inputStream is returned.
     */
    @Test
    void getInputStreamEnforcingOfCorrectEncoding() throws Exception {
        initContext();

        context.getInputStream();
        //this proofs that the encoding has been set:
        verify(httpServletRequest).setCharacterEncoding(anyString());
    }

    /**
     * We get an conetnt type that does not match any registered parsers.
     * This must also return null safely.
     */
    @Test
    void getServletContext() {
        initContext();

        Object o = context.getServletContext();

        assertNotNull(o);
        assertEquals(servletContext, o);
    }

    @Test
    void getScheme() {
        final String scheme = "http";
        when(httpServletRequest.getScheme()).thenReturn(scheme);

        initContext();

        assertEquals(scheme, context.getScheme());
    }

    @Test
    void isMultipart() {
        when(httpServletRequest.getContentType()).thenReturn("multipart/form-data");
        when(httpServletRequest.getMethod()).thenReturn("POST");

        initContext();

        assertTrue(context.isMultipart());
    }

    @Test
    void getUTF8ParameterInMultipart() throws Exception {
        String body = "------Ninja\r\n"
                + "Content-Disposition: form-data; name=\"utf8\"\r\n"
                + "\r\n"
                + "✓\r\n"
                + "------Ninja--\r\n";
        ServletInputStream sis = createHttpServletRequestInputStream(body.getBytes(NinjaConstant.UTF_8));

        when(httpServletRequest.getContentType()).thenReturn("multipart/form-data; boundary=----Ninja");
        when(httpServletRequest.getMethod()).thenReturn("POST");
        stubUploadLimits();

        when(httpServletRequest.getInputStream()).thenReturn(sis);

        initContext();

        assertEquals("✓", context.getParameter("utf8"));
    }

    @Test
    void getWindows1250ParameterInMultipart() throws Exception {
        String body = "------Ninja\r\n"
                + "content-disposition: form-data; name=\"field1\"\r\n"
                + "content-type: text/plain; charset=windows-1250\r\n"
                + "content-transfer-encoding: quoted-printable\r\n"
                + "\r\n"
                + "Joe owes €100.\r\n"
                + "------Ninja--\r\n";
        ServletInputStream sis = createHttpServletRequestInputStream(body.getBytes("windows-1250"));

        when(httpServletRequest.getContentType()).thenReturn("multipart/form-data; boundary=----Ninja");
        when(httpServletRequest.getMethod()).thenReturn("POST");
        stubUploadLimits();

        when(httpServletRequest.getInputStream()).thenReturn(sis);

        initContext();

        assertEquals("Joe owes €100.", context.getParameter("field1"));
    }

    private void stubUploadLimits() {
        lenient().when(ninjaProperties.get(NinjaConstant.UPLOADS_MAX_FILE_SIZE)).thenReturn("1024");
        lenient().when(ninjaProperties.get(NinjaConstant.UPLOADS_MAX_TOTAL_SIZE)).thenReturn("1024");
    }

    private ServletInputStream createHttpServletRequestInputStream(byte[] bytes) throws UnsupportedEncodingException {
        final ByteArrayInputStream bais = new ByteArrayInputStream(bytes);

        ServletInputStream sis = new ServletInputStream(){
            @Override
            public boolean isFinished() { return false; }
            @Override
            public boolean isReady() { return false; }
            @Override
            public void setReadListener(ReadListener readListener) { }
            @Override
            public int read() throws IOException { return bais.read(); }
        };
        return sis;
    }
}
