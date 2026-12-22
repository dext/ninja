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

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class HttpHeaderUtilsTest {
    @ParameterizedTest
    @ValueSource(strings = {"application/json; charset=utf-8", "application/json"})
    void getContentTypeFromContentTypeAndCharacterSetting(String contentType) {
        assertEquals("application/json", HttpHeaderUtils.getContentTypeFromContentTypeAndCharacterSetting(contentType));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
            # content type | fallback | expected
            application/json; charset=utf-8 | TEST_ENCODING | utf-8
            application/json;charset=utf-8 | TEST_ENCODING | utf-8
            application/json; charset=TEST_ENCODING | utf-8 | TEST_ENCODING
            application/json;charset=TEST_ENCODING | TEST_ENCODING | TEST_ENCODING
            # charset is not the last parameter
            multipart/form-data; charset=ISO-8859-1; boundary=httpclient_boundary_312a6424 | TEST_ENCODING | ISO-8859-1
            text/plain; charset=utf-8; format=flowed | TEST_ENCODING | utf-8
            multipart/form-data; boundary=abc; charset=ISO-8859-1 | TEST_ENCODING | ISO-8859-1
            # case and spaces of the parameter name
            application/json; Charset=utf-8 | TEST_ENCODING | utf-8
            application/json; CHARSET = utf-8 | TEST_ENCODING | utf-8
            # quoted
            application/json; charset="utf-8" | TEST_ENCODING | utf-8
            multipart/form-data; boundary="a;b"; charset=ISO-8859-1 | TEST_ENCODING | ISO-8859-1
            """)
    void readsTheCharset(String contentType, String fallback, String expectedCharset) {
        assertEquals(expectedCharset, HttpHeaderUtils.getCharsetOfContentType(contentType, fallback));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '`', textBlock = """
            application/json | TEST_ENCODING
            application/json | utf-8
            application/json; charset= | TEST_ENCODING
            application/json; charset="" | TEST_ENCODING
            multipart/form-data; boundary="charset=x;y" | TEST_ENCODING
            multipart/form-data; boundary=xcharset=y | TEST_ENCODING
            """)
    void fallsBackWhenThereIsNoCharset(String contentType, String fallback) {
        assertEquals(fallback, HttpHeaderUtils.getCharsetOfContentType(contentType, fallback));
    }
}
