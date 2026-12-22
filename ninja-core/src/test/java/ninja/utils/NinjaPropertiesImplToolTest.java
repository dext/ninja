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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.apache.commons.configuration.Configuration;
import org.apache.commons.configuration.PropertiesConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NinjaPropertiesImplToolTest {
    private Path baseDir;

    private final PropertiesConfiguration defaultConfiguration = new PropertiesConfiguration();
    private final Configuration compositeConfiguration = new PropertiesConfiguration();

    @BeforeEach
    void setUp(@TempDir Path tempDir) {
        baseDir = tempDir.resolve("not-created-yet");
    }

    @Test
    void missingSecretFailsInProdMode() {
        RuntimeException e = assertThrows(RuntimeException.class, () -> checkThatApplicationSecretIsSet(true));

        assertEquals("Fatal error. Key application.secret not set. Please fix that.", e.getMessage());
    }

    @Test
    void missingSecretCreatesNewOneInDevMode() throws IOException {
        Path devConf = baseDir.resolve("src/main/java/conf/application.conf");
        defaultConfiguration.setFileName(devConf.toString());

        checkThatApplicationSecretIsSet(false);

        assertEquals(64, compositeConfiguration.getString(NinjaConstant.applicationSecret).length());
        assertEquals(64, defaultConfiguration.getString(NinjaConstant.applicationSecret).length());
        assertTrue(Files.readString(devConf).contains(NinjaConstant.applicationSecret));
    }

    @ParameterizedTest(name = "isProd = {0}")
    @ValueSource(booleans = {true, false})
    void nothingHappensWhenApplicationSecretIsThere(boolean isProd) {
        compositeConfiguration.setProperty(NinjaConstant.applicationSecret, "secret");

        checkThatApplicationSecretIsSet(isProd);

        assertFalse(Files.exists(baseDir.resolve("src/main/java/conf/application.conf")));
    }

    private void checkThatApplicationSecretIsSet(boolean isProd) {
        NinjaPropertiesImplTool.checkThatApplicationSecretIsSet(isProd, baseDir.toString(), defaultConfiguration,
                compositeConfiguration);
    }
}
