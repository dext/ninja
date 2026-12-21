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

import com.google.common.collect.Maps;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringWriter;
import java.io.Writer;
import java.util.AbstractMap;
import java.util.Map.Entry;
import java.util.Map;
import java.util.stream.Stream;
import ninja.utils.ResponseStreams;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ResultTest {
    @Mock
    Context context;

    @Mock
    ResponseStreams responseStreams;

    @Test
    void newResultHasOnlyAStatusCode() {
        Result result = new Result(Result.SC_307_TEMPORARY_REDIRECT);
        assertEquals(Result.SC_307_TEMPORARY_REDIRECT, result.getStatusCode());
        assertEquals(0, result.getCookies().size());
        assertEquals(0, result.getHeaders().keySet().size());
    }

    @Test
    void getRenderable() {
        TestObject testObject = new TestObject();
        Result result = new Result(200);
        result.render(testObject);

        assertEquals(testObject, result.getRenderable());
    }

    @Test
    void rendersASingleObjectAsItIs() {
        TestObject testObject = new TestObject();
        Result result = new Result(200);
        result.render(testObject);

        assertSame(testObject, result.getRenderable());
    }

    @Test
    void setAndGetContentType() {
        Result result = new Result(200);
        result.contentType("text/my-funky-content-type");
        assertEquals("text/my-funky-content-type", result.getContentType());
    }

    @Test
    void addsHeaders() {
        Result result = new Result(200);

        result.addHeader("header1", "value1");
        result.addHeader("header2", "value2");

        assertEquals(2, result.getHeaders().size());
        assertEquals("value1", result.getHeaders().get("header1"));
        assertEquals("value2", result.getHeaders().get("header2"));
    }

    @Test
    void addsCookies() {
        Result result = new Result(200);
        result.addCookie(Cookie.builder("cookie1", "value1").build());
        result.addCookie(Cookie.builder("cookie2", "value2").build());

        assertEquals(2, result.getCookies().size());
        assertEquals("value1", result.getCookies().get(0).getValue());
        assertEquals("value2", result.getCookies().get(1).getValue());
    }

    @Test
    void unsetCookieAddsAnEmptyCookie() {
        Result result = new Result(200);
        result.unsetCookie("Cookie-to-be-unset");

        assertEquals(1, result.getCookies().size());

        assertEquals("Cookie-to-be-unset", result.getCookies().get(0).getName());
        assertEquals("", result.getCookies().get(0).getValue());
    }

    @Test
    void setAndGetStatus() {
        Result result = new Result(Result.SC_200_OK);

        result.status(Result.SC_501_NOT_IMPLEMENTED);

        assertEquals(Result.SC_501_NOT_IMPLEMENTED, result.getStatusCode());
    }

    @Test
    void setAndGetTemplate() {
        Result result = new Result(Result.SC_200_OK);

        result.template("/my/custom/template.ftl.html");

        assertEquals("/my/custom/template.ftl.html", result.getTemplate());
        assertEquals(Result.SC_200_OK, result.getStatusCode());
    }

    @Test
    void setAndGetJsonView() {
        Result result = new Result(Result.SC_200_OK);

        result.jsonView(TestObject.class);

        assertEquals(TestObject.class, result.getJsonView());
    }

    @ParameterizedTest
    @MethodSource
    void setsTheContentType(Result result, String contentType) {
        assertEquals(contentType, result.getContentType());
    }

    static Stream<Arguments> setsTheContentType() {
        return Stream.of(
                argumentSet("html", new Result(200).html(), Result.TEXT_HTML),
                argumentSet("json", new Result(200).json(), Result.APPLICATION_JSON));
    }

    @Test
    void utf8IsUsedAsDefaultCharset() {
        Result result = new Result(Result.SC_200_OK);

        assertEquals("utf-8", result.getCharset());
    }

    @Test
    void settingOfCharsetWorks() {
        Result result = new Result(Result.SC_200_OK);
        result.charset("iso-7777");

        assertEquals("iso-7777", result.getCharset());
    }

    @Test
    void nothingElseCanBeRenderedNextToARenderable() {
        Renderable renderable = (context, result) -> {};
        Result result = new Result(200);
        result.render(renderable);

        assertSame(renderable, result.getRenderable());
        assertThrows(IllegalArgumentException.class, () -> result.render(new TestObject()));
    }

    @ParameterizedTest
    @MethodSource
    void redirectSetsLocationAndStatus(Result redirect, int statusCode) {
        assertEquals(Map.of(Result.LOCATION, "http://example.com"), redirect.getHeaders());
        assertEquals(statusCode, redirect.getStatusCode());
    }

    static Stream<Arguments> redirectSetsLocationAndStatus() {
        return Stream.of(
                argumentSet("redirect", new Result(200).redirect("http://example.com"), Result.SC_303_SEE_OTHER),
                argumentSet("redirectTemporary", new Result(200).redirectTemporary("http://example.com"),
                        Result.SC_307_TEMPORARY_REDIRECT));
    }

    @Test
    void rendersAndClosesAnInputStream() throws IOException {
        InputStream input = spy(new ByteArrayInputStream(new byte[0]));
        when(responseStreams.getOutputStream()).thenReturn(new ByteArrayOutputStream());
        when(context.finalizeHeaders(any(Result.class))).thenReturn(responseStreams);

        Result result = Results.ok();
        result.render(input, true);
        ((Renderable) result.getRenderable()).render(context, result);

        verify(context).finalizeHeaders(any(Result.class));
        verify(input).read(any(byte[].class));
        verify(input).close();
    }

    @Test
    void rendersMultipleObjectsAsAMap() {
        TestObject testObject = new TestObject();

        // step 1: add one object.
        Result result = new Result(200);
        result.render(testObject);

        assertEquals(testObject, result.getRenderable());

        // step 2: add a second object (string is just a dummy)
        // => we expect to get a map from the result now...
        String string = new String("test");

        result.render(string);

        Map<String, Object> resultMap = assertInstanceOf(Map.class, result.getRenderable());
        assertEquals(string, resultMap.get("string"));
        assertEquals(testObject, resultMap.get("testObject"));

        // step 3: add same object => we expect an illegal argument exception as the map
        // cannot handle that case:
        TestObject anotherObject = new TestObject();
        assertThrows(IllegalArgumentException.class, () -> result.render(anotherObject));

        // step 4: add an entry
        Entry<String, Object> entry = new AbstractMap.SimpleImmutableEntry<String, Object>("anotherObject", anotherObject);
        result.render(entry);
        resultMap = (Map) result.getRenderable();
        assertEquals(3, resultMap.size());
        assertEquals(anotherObject, resultMap.get("anotherObject"));

        // step 5: add another map and check that conversion works:
        Map<String, Object> mapToRender = Maps.newHashMap();

        String anotherString = new String("anotherString");
        TestObject anotherTestObject = new TestObject();
        mapToRender.put("anotherString", anotherString);
        mapToRender.put("anotherTestObject", anotherTestObject);
        result.render(mapToRender);

        resultMap = (Map) result.getRenderable();
        assertEquals(2, resultMap.size());
        assertEquals(anotherString, resultMap.get("anotherString"));
        assertEquals(anotherTestObject, resultMap.get("anotherTestObject"));
    }

    @Test
    void rendersANamedObjectAsAMap() {
        String stringy = new String("stringy");

        Result result = new Result(200);
        result.render("stringy", stringy);
        Map<String, Object> resultMap = (Map) result.getRenderable();

        assertEquals(stringy, resultMap.get("stringy"));
    }

    @Test
    void rendersNamedObjectsAsAMap() {
        String object1 = new String("stringy1");
        String object2 = new String("stringy2");

        Result result = new Result(200);
        result.render("object1", object1);
        result.render("object2", object2);
        Map<String, Object> resultMap = (Map) result.getRenderable();

        assertEquals(object1, resultMap.get("object1"));
        assertEquals(object2, resultMap.get("object2"));
    }

    @Test
    void rendersARawString() throws Exception {
        String stringToRender = "{\"user\" : \"john@woo.com\"}";

        Result result = Results.json().renderRaw(stringToRender);

        Writer writer = new StringWriter();
        when(context.finalizeHeaders(result)).thenReturn(responseStreams);
        when(responseStreams.getWriter()).thenReturn(writer);

        Renderable renderable = (Renderable) result.getRenderable();

        renderable.render(context, result);

        verify(context).finalizeHeaders(result);
        assertEquals(stringToRender, writer.toString());
        assertEquals(Result.APPLICATION_JSON, result.getContentType());
    }

    /**
     * Simple helper to test if objects get copied to result.
     *
     */
    static class TestObject {
    }
}
