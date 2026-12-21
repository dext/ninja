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

import java.util.Properties;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MimeTypesTest {
    @Mock
    private NinjaProperties ninjaProperties;

    @ParameterizedTest
    @CsvSource(textBlock = """
            # built in
            superfilename.cab,    application/vnd.ms-cab-compressed
            superfilename.cat,    application/vndms-pkiseccat
            superfilename.cc,     text/x-c
            superfilename.ccad,   application/clariscad
            # from the properties
            superfilename.custom, application/custom
            """)
    void findsTheMimeTypeOfAFile(String fileName, String expectedMimeType) {
        Properties properties = new Properties();
        properties.put("mimetype.custom", "application/custom");
        when(ninjaProperties.getAllCurrentNinjaProperties()).thenReturn(properties);
        when(ninjaProperties.get("mimetype.custom")).thenReturn("application/custom");

        assertEquals(expectedMimeType, new MimeTypes(ninjaProperties).getMimeType(fileName));
    }
}
