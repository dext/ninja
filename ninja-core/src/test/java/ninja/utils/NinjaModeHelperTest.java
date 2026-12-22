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

import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class NinjaModeHelperTest {
    @AfterEach
    void clearMode() {
        System.clearProperty(NinjaConstant.MODE_KEY_NAME);
    }

    @Test
    void fallsBackToProdWhenNoModeIsSet() {
        assertEquals(Optional.empty(), NinjaModeHelper.determineModeFromSystemProperties());
        assertEquals(NinjaMode.prod, NinjaModeHelper.determineModeFromSystemPropertiesOrProdIfNotSet());
    }

    @ParameterizedTest
    @CsvSource({
            NinjaConstant.MODE_TEST + ", test",
            NinjaConstant.MODE_DEV + ", dev",
            NinjaConstant.MODE_PROD + ", prod"})
    void readsTheModeFromTheSystemProperty(String property, NinjaMode expectedMode) {
        System.setProperty(NinjaConstant.MODE_KEY_NAME, property);

        assertEquals(Optional.of(expectedMode), NinjaModeHelper.determineModeFromSystemProperties());
        assertEquals(expectedMode, NinjaModeHelper.determineModeFromSystemPropertiesOrProdIfNotSet());
    }
}
