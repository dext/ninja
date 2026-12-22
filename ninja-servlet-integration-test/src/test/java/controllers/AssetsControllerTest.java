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

import java.util.Map;
import ninja.NinjaTest;
import org.apache.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalToIgnoringCase;
import static org.hamcrest.Matchers.not;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class AssetsControllerTest extends NinjaTest {
    @Test
    void settingOfMimeTypeWorks() {
        HttpResponse httpResponse = ninjaTestBrowser.makeRequestAndGetResponse(
                getServerAddress() + "assets/files/test_for_mimetypes.dxf",
                Map.of());

        // this is a mimetype nobody knows of...
        // but it is listetd in the ninja mimetypes... therefore it will be found
        // servers change case & whitespace (e.g. jetty 9.2 vs. 9.3)
        String contentType = httpResponse.getHeaders("Content-Type")[0].getValue();
        assertThat(contentType.replace(" ", ""), equalToIgnoringCase("application/dxf;charset=UTF-8"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "assets/js/google-code-prettify/prettify.css",
            "assets/webjars/bootstrap/3.3.4/css/bootstrap.min.css"
    })
    void assetsWork(String path) {
        HttpResponse httpResponse = ninjaTestBrowser.makeRequestAndGetResponse(getServerAddress() + path, Map.of());

        assertEquals(200, httpResponse.getStatusLine().getStatusCode());
    }

    @Test
    void staticAssetsDoNotSetNinjaCookies() {
        Map<String, String> headers = Map.of("Cookie", "NINJA_FLASH=\"success=This+is+a+flashed+success+-+with+placeholder%3A+PLACEHOLDER\";Path=/");

        HttpResponse httpResponse = ninjaTestBrowser.makeRequestAndGetResponse(
                getServerAddress() + "assets/files/test_for_mimetypes.dxf",
                headers);

        // static assets should not set any session information
        // ... and static assets should not set any flash information
        assertNull(httpResponse.getFirstHeader("Set-Cookie"));
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "assets/js/prettify.js/../../../conf/application.conf",
            "assets/js/prettify.js%2F..%2F..%2F..%2Fconf%2Fapplication.conf"
    })
    void securityRelativePathIntoOtherDirectoryDoesNotWork(String path) {
        String response = ninjaTestBrowser.makeRequest(getServerAddress() + path);

        assertThat(response, not(containsString("application.secret")));
    }

    @Test
    void serveStaticWithoutFileNameParam() {
        String response = ninjaTestBrowser.makeRequest(
            getServerAddress() + "robots.txt");

        assertThat(response, containsString("User-agent: *"));
    }
}
