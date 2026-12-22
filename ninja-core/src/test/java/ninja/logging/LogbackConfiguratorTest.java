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

package ninja.logging;

import ninja.utils.NinjaProperties;
import org.junit.jupiter.api.AfterEach;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LogbackConfiguratorTest {
    @Mock
    NinjaProperties ninjaProperties;

    @AfterEach
    void clearSystemProperty() {
        System.clearProperty(LogbackConfigurator.LOGBACK_CONFIGURATION_FILE_PROPERTY);
    }

    @Test
    void aSystemPropertySkipsInitializationFromApplicationConf() {
        System.setProperty(LogbackConfigurator.LOGBACK_CONFIGURATION_FILE_PROPERTY, "/srv/logback_prod.xml");

        LogbackConfigurator.initConfiguration(ninjaProperties);

        verify(ninjaProperties, never()).get(anyString());
    }

    @Test
    void configurationFromApplicationConfWorks() {
        when(ninjaProperties.get(LogbackConfigurator.LOGBACK_CONFIGURATION_FILE_PROPERTY)).thenReturn("logback_production.xml");

        LogbackConfigurator.initConfiguration(ninjaProperties);

        verify(ninjaProperties).get(LogbackConfigurator.LOGBACK_CONFIGURATION_FILE_PROPERTY);
    }
}
