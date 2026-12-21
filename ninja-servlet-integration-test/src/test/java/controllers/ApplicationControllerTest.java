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

package controllers;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.Maps;
import java.io.IOException;
import java.util.Map;
import models.FormObject;
import models.Person;
import models.PersonWithParameters;
import ninja.RecycledNinjaServerTester;
import ninja.utils.NinjaTestBrowser;
import org.apache.http.Header;
import org.apache.http.HttpResponse;
import org.apache.http.cookie.Cookie;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.CoreMatchers.startsWith;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.hasEntry;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ApplicationControllerTest extends RecycledNinjaServerTester {
    private final NinjaTestBrowser ninjaTestBrowser = new NinjaTestBrowser();

    @Test
    void redirectWorks() {
        String result = ninjaTestBrowser.makeRequest(withBaseUrl("/redirect"));

        // If the redirect has worked we must see the following text
        // from the index screen:
        assertThat(result, containsString("Integration Test"));
    }

    @ParameterizedTest
    @CsvSource({"/lambda_anonymous, Hi!", "/lambda_anonymous_args?a=joe, Query: joe"})
    void lambdaRoutesWork(String path, String expectedContent) {
        assertThat(ninjaTestBrowser.makeRequest(withBaseUrl(path)), containsString(expectedContent));
    }

    @Test
    void htmlEscapingInTemplateWorks() {
        String result = ninjaTestBrowser.makeRequest(withBaseUrl("/htmlEscaping"));

        assertThat(result, containsString(
                "&lt;script&gt;alert(&#39;Hello! &lt;&gt;&amp;&quot;&#39;&#39;);&lt;/script&gt;"));
    }

    @Test
    void makeSureSessionsGetSentToClient() {
        HttpResponse httpResponse =
                ninjaTestBrowser.makeRequestAndGetResponse(withBaseUrl("/session"), Map.of());

        // Test that cookies get transported to consumer:
        assertEquals(1, ninjaTestBrowser.getCookies().size());
        Cookie cookie = ninjaTestBrowser.getCookieWithName("NINJA_SESSION");

        assertNotNull(cookie);
        assertThat(cookie.getValue(), containsString("___TS"));
        assertThat(cookie.getValue(), containsString("username"));
        assertThat(cookie.getValue(), containsString("kevin"));
    }

    @Test
    void sessionCookieIsSentWithSameSiteLax() {
        HttpResponse httpResponse = ninjaTestBrowser.makeRequestAndGetResponse(
                withBaseUrl("/session"), Map.of());

        Header[] setCookieHeaders = httpResponse.getHeaders("Set-Cookie");
        assertEquals(1, setCookieHeaders.length);
        String setCookie = setCookieHeaders[0].getValue();
        assertThat(setCookie, startsWith("NINJA_SESSION="));
        assertThat(setCookie, containsString("; SameSite=Lax"));
        assertThat(setCookie, containsString("; HttpOnly"));
        assertThat(setCookie, containsString("; Max-Age=3600"));
    }

    @Test
    void pathParamParsingWorks() {
        // Simply connect to the userDashboard place
        // and make sure that parsing of paramters works as expected.


        String response =
                ninjaTestBrowser.makeRequest(withBaseUrl("/user/12345/john@example.com/userDashboard"));

        assertThat(response, containsString("john@example.com"));
        assertThat(response, containsString("12345"));
        // Assert that reverse routing works:
        assertThat(response, containsString("By the way... Reverse url of this rawUrl is: /user/12345/john@example.com/userDashboard"));
    }

    @Test
    void validationWorks() {
        assertEquals("\"john@example.com\"", ninjaTestBrowser.makeRequest(withBaseUrl("/validation?email=john@example.com")));

        assertEquals(
                "[{\"field\":\"email\",\"constraintViolation\":{\"messageKey\":\"validation.required.violation\",\"fieldKey\":\"email\",\"defaultMessage\":\"email is required\",\"messageParams\":[]}}]",
                ninjaTestBrowser.makeRequest(withBaseUrl("/validation")).trim());
    }

    @Test
    void postFormParsingWorks() throws IOException {
        Map<String, String> formParameters = Maps.newHashMap();

        formParameters.put("name", "tester");
        formParameters.put("email", "test@email.com");

        formParameters.put("primInt", "593765");
        formParameters.put("objInt", "593766");

        formParameters.put("primLong", "-3957393");
        formParameters.put("objLong", "-3957394");

        formParameters.put("primFloat", "78.12");
        formParameters.put("objFloat", "79.22");

        formParameters.put("primDouble", "694.56");
        formParameters.put("objDouble", "696.76");

        formParameters.put("primBoolean", "false");
        formParameters.put("objBoolean", "true");

        formParameters.put("primByte", "111");
        formParameters.put("objByte", "112");

        formParameters.put("primShort", "32456");
        formParameters.put("objShort", "32455");

        formParameters.put("primChar", "Z");
        formParameters.put("objChar", "X");

        String response =
                ninjaTestBrowser.makePostRequestWithFormParameters(
                        withBaseUrl("/form"),
                        Map.of(),
                        formParameters);

        ObjectMapper objectMapper = new ObjectMapper();
        FormObject returnedObject = objectMapper.readValue(response, FormObject.class);

        // And assert that returned object has same values
        assertEquals("tester", returnedObject.name);
        assertEquals("test@email.com", returnedObject.getEmail());

        assertEquals(593765, returnedObject.primInt);
        assertEquals(593766, returnedObject.objInt.intValue());

        assertEquals(-3957393L, returnedObject.primLong);
        assertEquals(-3957394L, returnedObject.objLong.longValue());

        assertEquals(78.12, returnedObject.primFloat, 0.001);
        assertEquals(79.22, returnedObject.objFloat, 0.001f);

        assertEquals(694.56, returnedObject.primDouble, 0.001);
        assertEquals(696.76, returnedObject.objDouble, 0.001d);

        assertFalse(returnedObject.isPrimBoolean());
        assertTrue(returnedObject.getObjBoolean());

        assertEquals(111, returnedObject.getPrimByte());
        assertEquals(112, returnedObject.getObjByte().byteValue());

        assertEquals(32456, returnedObject.getPrimShort());
        assertEquals(32455, returnedObject.getObjShort().shortValue());

        assertEquals('Z', returnedObject.getPrimChar());
        assertEquals('X', returnedObject.getObjChar().charValue());
    }

    @Test
    void postEntityWithQueryParametersWorks() throws IOException {
        final ObjectMapper objectMapper = new ObjectMapper();

        final String formRequestResponse = ninjaTestBrowser.makePostRequestWithFormParameters(
            withBaseUrl("/form_with_parameters?a=1&b=hello&c=%E2%82%AC"),
            null,
            ImmutableMap.of("name", "Joe"));

        // parse response with object mapper
        final PersonWithParameters person1 = objectMapper.readValue(formRequestResponse, PersonWithParameters.class);

        assertThat(person1.getName(), is("Joe"));
        assertThat(person1.getParameters(), hasEntry("a", "1"));
        assertThat(person1.getParameters(), hasEntry("b", "hello"));
        assertThat(person1.getParameters(), hasEntry("c", "\u20AC"));
        assertThat(person1.getA(), is(1L));
        assertThat(person1.getB(), is("hello"));

        // post json request now
        final Person person2 = new Person();
        person2.name = "Joe";

        final String jsonRequestResponse = ninjaTestBrowser.postJson(
            withBaseUrl("/form_with_parameters?a=1&b=hello&c=%E2%82%AC"),
            person2);

        // parse response with object mapper
        final PersonWithParameters person3 = objectMapper.readValue(jsonRequestResponse, PersonWithParameters.class);

        assertThat(person3.getName(), is("Joe"));
        assertThat(person3.getParameters(), hasEntry("a", "1"));
        assertThat(person3.getParameters(), hasEntry("b", "hello"));
        assertThat(person3.getParameters(), hasEntry("c", "\u20AC"));
        assertThat(person3.getA(), is(1L));
        assertThat(person3.getB(), is("hello"));
    }

    @Test
    void directObjectRenderingWorks() {
        String response =
                ninjaTestBrowser.makeRequest(withBaseUrl("/direct_rendering"));

        assertThat(response, containsString("test_name"));
        assertThat(response, containsString("13579"));
        assertThat(response, containsString("-2954"));
    }

    @ParameterizedTest
    @CsvSource({
            "/flash_success, This is a flashed success - with placeholder: PLACEHOLDER",
            "/flash_error, This is a flashed error - with placeholder: PLACEHOLDER",
            "/flash_any, This is an arbitrary message as flash message - with placeholder: PLACEHOLDER"
    })
    void flashMessagesWork(String path, String expectedMessage) {
        assertThat(ninjaTestBrowser.makeRequest(withBaseUrl(path)), containsString(expectedMessage));
    }

    @Test
    void cachingWorks() {
        String response =
                ninjaTestBrowser.makeRequest(withBaseUrl("/test_caching"));

        // First request => no caching
        assertThat(response, containsString("No cache key set."));

        response =
                ninjaTestBrowser.makeRequest(withBaseUrl("/test_caching"));

        // Second request hits cache:
        assertThat(response, containsString("Cache key is: cacheKeyValue"));
    }

    @Test
    void jsonPWorks() {
        String response =
                ninjaTestBrowser.makeRequest(withBaseUrl("/jsonp?callback=App.callback"));
        assertEquals("App.callback({\"object\":\"value\"})", response);
    }

    @Test
    void badRequestWorks() {
        String response =
                ninjaTestBrowser.makeRequest(withBaseUrl("/bad_request"));
        assertThat(response, containsString("bad request"));
    }

    @Test
    void reverseRoutingWorks() {
        String response =
                ninjaTestBrowser.makeRequest(withBaseUrl("/test_reverse_routing"));

        assertThat(response, containsString("<li>/user/100000/me@me.com/userDashboard</li>"));
        assertThat(response, containsString("<li>//cdn.jsdelivr.net/webjars/bootstrap/3.3.4/css/bootstrap.min.css</li>"));
        assertThat(response, containsString("<li>/assets/webjars/bootstrap/3.3.4/css/bootstrap.css</li>"));
        assertThat(response, containsString("<li>/assets/css/custom.css</li>"));
    }

    @Test
    void getContextPathWorks() {
        String response =
                ninjaTestBrowser.makeRequest(withBaseUrl("/test_get_context_path_works"));

        // both should be blank. We make sure we don't get any strange "/" delimiters or so...
        assertThat(response, containsString("<li>ninjaProperties.getContextPath(): </li>"));
        assertThat(response, containsString("<li>context.getContextPath(): </li>"));
    }

    public void test_that_freemarker_emits_400_when_template_not_found() {
        String response =
                ninjaTestBrowser.makeRequest(withBaseUrl("/test_that_freemarker_emits_400_when_template_not_found"));

        // both should be blank. We make sure we don't get any strange "/" delimiters or so...
        assertThat(response, containsString("<title>400 - Bad Request.</title>"));
    }
}
