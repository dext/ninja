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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;

class I18nControllerTest extends NinjaTest {
    private static final String TEXT_EN =
            "Hello - this is an i18n message in the templating engine with placeholder: Yea!";
    private static final String TEXT_DE =
            "Hallo - das ist eine internationalisierte Nachricht in der Templating Engine mit placeholder: Yea!";

    @ParameterizedTest(name = "{0}")
    @CsvSource({
            "en-US, " + TEXT_EN,
            "de-DE, " + TEXT_DE,
            "de-DE, Implicit language is: de-DE"
    })
    void languageComesFromTheAcceptLanguageHeader(String acceptLanguage, String expectedText) {
        assertThat(request("/i18n", acceptLanguage), containsString(expectedText));
    }

    @ParameterizedTest(name = "{0}, Accept-Language {1}")
    @CsvSource({
            "/i18n/en, de-DE, " + TEXT_EN,
            "/i18n/de, de-DE, " + TEXT_DE,
            "/i18n/tk, de-DE, " + TEXT_EN,
            "/i18n/tk, , " + TEXT_EN
    })
    void explicitLanguageWins(String path, String acceptLanguage, String expectedText) {
        assertThat(request(path, acceptLanguage), containsString(expectedText));
    }

    private String request(String path, String acceptLanguage) {
        Map<String, String> headers = acceptLanguage == null ? Map.of() : Map.of("Accept-Language", acceptLanguage);
        return ninjaTestBrowser.makeRequest(getServerAddress() + path, headers);
    }
}
