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

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;

/**
 * NOTE: almost all functionality of the route matching is tested via
 * RouteBuilderImplTest.
 *
 * @author ra
 */
class RouteTest {
    // Groups in a regex become non-capturing, because people may want both "/users/mike" and "/mike" in one route:
    // https://github.com/ninjaframework/ninja/issues/497
    @ParameterizedTest
    @CsvSource(textBlock = """
            /me/{username: .*},                       /me/(.*)
            /me/{username: [a-zA-Z][a-zA-Z_0-9]},     /me/([a-zA-Z][a-zA-Z_0-9])
            /me/{username},                           /me/([^/]*)
            /me/{id: \\d+},                           /me/(\\d+)
            (/users)?/{user},                         (?:/users)?/([^/]*)
            """)
    void convertsRawUriToRegex(String rawUri, String regex) {
        assertThat(Route.convertRawUriToRegex(rawUri), is(regex));
    }
}
