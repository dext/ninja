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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import static ninja.utils.TimeUtil.parseDuration;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertEquals;

class TimeUtilTest {
    @ParameterizedTest
    @CsvSource(textBlock = """
            0d,          0
            1d,          86400
            30d,         2592000
            0h,          0
            1h,          3600
            24h,         86400
            0mn,         0
            0min,        0
            1mn,         60
            1min,        60
            59mn,        3540
            59min,       3540
            0s,          0
            1s,          1
            10s,         10
            1234567890s, 1234567890
            """)
    void parsesADurationToSeconds(String duration, int expectedSeconds) {
        assertEquals(expectedSeconds, parseDuration(duration));
    }

    @Test
    void durationCannotBeNull() {
        assertThatThrownBy(() -> parseDuration(null))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("duration cannot be null");
    }

    @ParameterizedTest
    @ValueSource(strings = {"NOT_A_VALID_INPUT", "24x"})
    void invalidDurationFormat(String duration) {
        assertThatThrownBy(() -> parseDuration(duration))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Invalid duration pattern : " + duration);
    }
}
