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

import java.util.Date;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.Parameter;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

@ParameterizedClass
@CsvSource(textBlock = """
        0, 'Thu, 01 Jan 1970 00:00:00 GMT'
        1346839077523, 'Wed, 05 Sep 2012 09:57:57 GMT'
        """)
class DateUtilImplTest {
    @Parameter(0)
    long millis;

    @Parameter(1)
    String httpDate;

    @Test
    void formatForHttpHeaderDate() {
        assertEquals(httpDate, DateUtil.formatForHttpHeader(new Date(millis)));
    }

    @Test
    void formatForHttpHeaderLong() {
        assertEquals(httpDate, DateUtil.formatForHttpHeader(millis));
    }

    // An HTTP date has no milliseconds. Date.toString() leaves them out as well.
    @Test
    void parseHttpDateFormat() {
        assertEquals(new Date(millis).toString(), DateUtil.parseHttpDateFormat(httpDate).toString());
    }

    @Test
    void parseHttpDateFormatToDateTime() {
        assertEquals(new Date(millis).toString(), DateUtil.parseHttpDateFormatToDateTime(httpDate).toDate().toString());
    }
}
