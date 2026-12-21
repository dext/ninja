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

package ninja.template;

import freemarker.template.SimpleDate;
import freemarker.template.SimpleScalar;
import freemarker.template.TemplateModel;
import java.sql.Date;
import java.sql.Time;
import java.sql.Timestamp;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;
import org.joda.time.LocalDateTime;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Named.named;
import static org.junit.jupiter.params.provider.Arguments.arguments;

/**
 *
 * @author James Moger
 */
class TemplateEngineFreemarkerPrettyTimeMethodTest {
    // 25 hours are "yesterday" even when the clocks change
    private static final long YESTERDAY = LocalDateTime.now().minusHours(25).toDateTime().getMillis();

    @ParameterizedTest(name = "{0} in {1}")
    @MethodSource
    void describesTheAgeOfADate(SimpleDate date, Locale locale, String expected) throws Exception {
        TemplateModel description = new TemplateEngineFreemarkerPrettyTimeMethod(locale).exec(List.of(date));

        assertThat(((SimpleScalar) description).getAsString(), equalTo(expected));
    }

    static Stream<Arguments> describesTheAgeOfADate() {
        Map<Locale, String> expectations = Map.of(
                Locale.ENGLISH, "1 day ago",
                Locale.GERMAN, "vor 1 Tag",
                Locale.FRENCH, "il y a 1 jour",
                Locale.ITALIAN, "1 giorno fa",
                Locale.CHINESE, "1 天 前",
                Locale.JAPANESE, "1日前",
                Locale.KOREAN, "1일 전");
        List<Named<SimpleDate>> dates = List.of(
                named("java.util.Date", new SimpleDate(new java.util.Date(YESTERDAY), SimpleDate.DATE)),
                named("java.sql.Date", new SimpleDate(new Date(YESTERDAY))),
                named("java.sql.Time", new SimpleDate(new Time(YESTERDAY))),
                named("java.sql.Timestamp", new SimpleDate(new Timestamp(YESTERDAY))));
        return dates.stream().flatMap(date -> expectations.entrySet().stream()
                .map(entry -> arguments(date, entry.getKey(), entry.getValue())));
    }
}
