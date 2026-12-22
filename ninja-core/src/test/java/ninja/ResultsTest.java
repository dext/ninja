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

import java.util.stream.Stream;
import ninja.utils.NoHttpBody;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.params.provider.Arguments.argumentSet;

class ResultsTest {
    @ParameterizedTest
    @MethodSource
    void setsTheStatusCode(Result result, int statusCode) {
        assertEquals(statusCode, result.getStatusCode());
    }

    static Stream<Arguments> setsTheStatusCode() {
        return Stream.of(
                argumentSet("status(200)", Results.status(200), 200),
                argumentSet("ok", Results.ok(), 200),
                argumentSet("notFound", Results.notFound(), Result.SC_404_NOT_FOUND),
                argumentSet("forbidden", Results.forbidden(), Result.SC_403_FORBIDDEN),
                argumentSet("badRequest", Results.badRequest(), Result.SC_400_BAD_REQUEST),
                argumentSet("internalServerError", Results.internalServerError(), Result.SC_500_INTERNAL_SERVER_ERROR));
    }

    @Test
    void noContentHasNoBody() {
        Result result = Results.noContent();

        assertEquals(Result.SC_204_NO_CONTENT, result.getStatusCode());
        assertInstanceOf(NoHttpBody.class, result.getRenderable());
    }

    @ParameterizedTest
    @MethodSource
    void redirectHasALocationAndNoBody(Result redirect, int statusCode) {
        assertEquals(statusCode, redirect.getStatusCode());
        assertEquals("http://example.com", redirect.getHeaders().get(Result.LOCATION));
        assertInstanceOf(NoHttpBody.class, redirect.getRenderable());
    }

    static Stream<Arguments> redirectHasALocationAndNoBody() {
        return Stream.of(
                argumentSet("redirect", Results.redirect("http://example.com"), Result.SC_303_SEE_OTHER),
                argumentSet("redirectTemporary", Results.redirectTemporary("http://example.com"),
                        Result.SC_307_TEMPORARY_REDIRECT));
    }

    @ParameterizedTest
    @MethodSource
    void setsTheContentTypeAndStatusCode(Result result, String contentType, int statusCode) {
        assertEquals(contentType, result.getContentType());
        assertEquals(statusCode, result.getStatusCode());
    }

    static Stream<Arguments> setsTheContentTypeAndStatusCode() {
        return Stream.of(
                argumentSet("contentType", Results.contentType("text/my-cool-content-type"),
                        "text/my-cool-content-type", Result.SC_200_OK),
                argumentSet("html", Results.html(), Result.TEXT_HTML, Result.SC_200_OK),
                argumentSet("html with status code", Results.html().status(Result.SC_300_MULTIPLE_CHOICES),
                        Result.TEXT_HTML, Result.SC_300_MULTIPLE_CHOICES),
                argumentSet("json", Results.json(), Result.APPLICATION_JSON, Result.SC_200_OK),
                argumentSet("xml", Results.xml(), Result.APPLICATION_XML, Result.SC_200_OK),
                argumentSet("TODO", Results.TODO(), Result.APPLICATION_JSON, Result.SC_501_NOT_IMPLEMENTED));
    }

    @Test
    void jsonRendersAnObject() {
        TestObject testObject = new TestObject();

        Result result = Results.json().render(testObject);

        assertEquals(Result.SC_200_OK, result.getStatusCode());
        assertEquals(Result.APPLICATION_JSON, result.getContentType());
        assertEquals(testObject, result.getRenderable());
    }

    @Test
    void asyncIsAnAsyncResult() {
        assertInstanceOf(AsyncResult.class, Results.async());
    }

    private static class TestObject {
    }
}
