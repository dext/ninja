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

package ninja.utils;

import org.apache.commons.configuration.Configuration;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NinjaConstantTest {
    /**
     * conf/all_constants.conf spells every key out by hand, so a typo in {@link NinjaConstant} shows up here.
     */
    private final Configuration configuration = SwissKnife.loadConfigurationInUtf8("conf/all_constants.conf");

    @ParameterizedTest
    @CsvSource({
            NinjaConstant.applicationLanguages + ", LANGUAGES",
            NinjaConstant.applicationCookiePrefix + ", PREFIX",
            NinjaConstant.applicationName + ", NAME",
            NinjaConstant.applicationSecret + ", SECRET",
            NinjaConstant.serverName + ", SERVER_NAME",
            NinjaConstant.sessionExpireTimeInSeconds + ", 9999",
            NinjaConstant.sessionSendOnlyIfChanged + ", false",
            NinjaConstant.sessionTransferredOverHttpsOnly + ", false",
            NinjaConstant.sessionHttpOnly + ", true"})
    void constantIsTheKeyUsedInTheConfiguration(String key, String expectedValue) {
        assertEquals(expectedValue, configuration.getString(key));
    }
}
