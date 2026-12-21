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

import ninja.NinjaFluentLeniumTest;
import org.junit.jupiter.api.Test;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;

class AuthenticityFormTest extends NinjaFluentLeniumTest {
    @Test
    void authenticitySuccess() {
        goTo("/authenticate");
        assertThat(pageSource(), containsString("Login"));

        $("#login").click();

        assertThat(pageSource(), containsString("only visible with valid authenticationToken"));
    }

    @Test
    void authenticityFails() {
        goTo("/notauthenticate");
        assertThat(pageSource(), containsString("Login"));

        $("#login").click();

        assertThat(pageSource(), not(containsString("only visible with valid authenticationToken")));
    }
}
