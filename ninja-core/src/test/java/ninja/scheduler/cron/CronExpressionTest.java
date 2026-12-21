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
package ninja.scheduler.cron;

import java.time.LocalDateTime;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CronExpressionTest {
    @ParameterizedTest(name = "[{0}] after {1} is {2}")
    @CsvSource(delimiter = '|', textBlock = """
            # every second, minute, hour, day and month
            * * * * * *         | 2022-01-23T12:00:00 | 2022-01-23T12:00:01
            0 * * * * *         | 2022-01-23T12:00:00 | 2022-01-23T12:01:00
            0 0 * * * *         | 2022-01-23T12:00:00 | 2022-01-23T13:00:00
            0 0 0 * * *         | 2022-01-23T12:00:00 | 2022-01-24T00:00:00
            0 0 0 1 * *         | 2022-02-23T12:00:00 | 2022-03-01T00:00:00
            # twice a day from Monday to Friday: from a Wednesday, and from a Friday to the next Monday
            0 30 2,14 * * 1-5   | 2022-02-23T12:00:00 | 2022-02-23T14:30:00
            0 30 2,14 * * 1-5   | 2022-02-25T22:00:00 | 2022-02-28T02:30:00
            # every Monday
            30 28 22 * * 1      | 2022-02-23T12:00:00 | 2022-02-28T22:28:30
            # every 5 seconds
            */5 * * * * *       | 2022-02-25T12:00:05 | 2022-02-25T12:00:10
            */5 * * * * *       | 2022-02-25T12:00:11 | 2022-02-25T12:00:15
            # every second day of the month
            0 59 23 */2 * *     | 2022-02-25T12:00:00 | 2022-02-26T23:59:00
            0 59 23 */2 * *     | 2022-02-26T23:59:00 | 2022-02-28T23:59:00
            # from the 2nd to the 5th of each month
            0 12 10 2-5 * *     | 2022-02-25T12:00:00 | 2022-03-02T10:12:00
            0 12 10 2-5 * *     | 2022-03-02T10:12:00 | 2022-03-03T10:12:00
            0 12 10 2-5 * *     | 2022-03-04T10:12:00 | 2022-03-05T10:12:00
            0 12 10 2-5 * *     | 2022-03-05T10:12:00 | 2022-04-02T10:12:00
            """)
    void findsTheNextTrigger(String expression, LocalDateTime now, LocalDateTime expected) {
        long delay = new CronExpression(expression).getNextDelayMilliseconds(now);

        assertEquals(expected, now.plusSeconds(delay / 1000));
    }

    @ParameterizedTest(name = "{0}: [{1}]")
    @CsvSource(delimiter = '|', textBlock = """
            value too high         | 125 12 10 2-5 * *
            value in list too high | 1,2,71,4 12 10 2-5 * *
            too few parts          | 1,2,71,4 * *
            too many wildcards     | 0 12 10 2-5 ** *
            """)
    void rejectsABadExpression(String description, String expression) {
        assertThrows(BadCronExpressionException.class, () -> new CronExpression(expression));
    }
}
