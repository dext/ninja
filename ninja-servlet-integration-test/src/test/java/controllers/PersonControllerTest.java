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
import com.fasterxml.jackson.dataformat.xml.XmlMapper;
import java.util.Map;
import models.Person;
import ninja.NinjaTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;

class PersonControllerTest extends NinjaTest {
    private static final String NAME = "zeeess name - and some utf8 => öäü";
    private static final String HTML = "Person is: zeeess name - and some utf8 =&gt; öäü";

    private final Person person = new Person();

    @BeforeEach
    void setUp() {
        person.name = NAME;
    }

    @Test
    void postPersonJson() throws Exception {
        String response = ninjaTestBrowser.postJson(getServerAddress() + "api/person.json", person);

        assertEquals(NAME, new ObjectMapper().readValue(response, Person.class).name);
    }

    @Test
    void postPersonXml() throws Exception {
        String response = ninjaTestBrowser.postXml(getServerAddress() + "api/person.xml", person);

        assertEquals(NAME, new XmlMapper().readValue(response, Person.class).name);
    }

    @ParameterizedTest
    @CsvSource({
            "text/html, " + HTML,
            "application/json, {\"name\":\"" + NAME + "\"}",
            "application/xml, <Person><name>" + NAME + "</name></Person>"
    })
    void contentNegotiationWithoutFallback(String accept, String expectedResponse) {
        assertEquals(expectedResponse, request("api/person", accept));
    }

    @Test
    void contentNegotiationWithoutFallbackRefusesAnUnsupportedType() {
        assertThat(request("api/person", "text/plain"),
                containsString("Oops. That&#39;s a bad request and all we know."));
    }

    @ParameterizedTest
    @ValueSource(strings = {"text/html", "application/xml", "application/unknown_content_type"})
    void contentNegotiationWithFallback(String accept) {
        assertEquals(HTML, request("api/person_with_content_negotiation_fallback", accept));
    }

    private String request(String path, String accept) {
        return ninjaTestBrowser.makeRequest(getServerAddress() + path, Map.of("Accept", accept));
    }
}
