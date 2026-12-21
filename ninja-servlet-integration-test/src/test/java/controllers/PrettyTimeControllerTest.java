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

class PrettyTimeControllerTest extends NinjaTest {
    @ParameterizedTest
    @CsvSource({
            "en-US, 1 day ago",
            "de-DE, vor 1 Tag",
            "fr-FR, il y a 1 jour",
            "it-IT, 1 giorno fa",
            "zh-CN, 1 天 前",
            "ja-JP, 1日前",
            "ko-KO, 1일 전"
    })
    void prettyTimeWorks(String acceptLanguage, String expectedText) {
        String result = ninjaTestBrowser.makeRequest(
                getServerAddress() + "/prettyTime", Map.of("Accept-Language", acceptLanguage));

        assertThat(result, containsString(expectedText));
    }
}
