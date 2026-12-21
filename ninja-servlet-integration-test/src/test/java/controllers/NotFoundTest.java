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

import ninja.NinjaDocTester;
import ninja.utils.Message;
import ninja.utils.NinjaConstant;
import org.doctester.testbrowser.HttpConstants;
import org.doctester.testbrowser.Request;
import org.doctester.testbrowser.Response;
import org.junit.jupiter.api.Test;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;

class NotFoundTest extends NinjaDocTester {
    @Test
    void notFoundWorksHtml() {
        Response response = makeRequest(notFoundRequest());

        assertEquals(404, response.httpStatus);
        assertThat(response.payload, containsString("The requested route cannot be found."));
    }

    @Test
    void notFoundWorksJson() {
        Response response = makeRequest(
                notFoundRequest().addHeader(HttpConstants.HEADER_ACCEPT, HttpConstants.APPLICATION_JSON));

        assertEquals(404, response.httpStatus);
        assertEquals(NinjaConstant.I18N_NINJA_SYSTEM_NOT_FOUND_TEXT_DEFAULT, response.payloadJsonAs(Message.class).text);
    }

    @Test
    void notFoundWorksXml() {
        Response response = makeRequest(
                notFoundRequest().addHeader(HttpConstants.HEADER_ACCEPT, HttpConstants.APPLICATION_XML));

        assertEquals(404, response.httpStatus);
        assertEquals(NinjaConstant.I18N_NINJA_SYSTEM_NOT_FOUND_TEXT_DEFAULT, response.payloadXmlAs(Message.class).text);
    }

    private Request notFoundRequest() {
        return Request.GET().url(testServerUrl().path("/_non_existing_url"));
    }
}
