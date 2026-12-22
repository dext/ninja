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

package ninja.i18n;

import java.util.Date;
import java.util.Map;
import java.util.Optional;
import ninja.Context;
import ninja.Cookie;
import ninja.Result;
import ninja.Results;
import ninja.utils.NinjaConstant;
import ninja.utils.NinjaProperties;
import org.joda.time.DateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.hasEntry;
import static org.hamcrest.Matchers.hasKey;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MessagesImplTest {
    private static final Date FIRST_OF_JANUARY_1970 = new DateTime(1970, 1, 1, 1, 1).toDate();

    @Mock
    private NinjaProperties ninjaProperties;

    @Mock
    private Context context;

    private Lang lang;
    private Messages messages;

    @BeforeEach
    void setUp() {
        when(ninjaProperties.getStringArray(NinjaConstant.applicationLanguages)).thenReturn(new String[] {"en", "de", "fr-FR"});
        lang = new LangImpl(ninjaProperties);
        messages = new MessagesImpl(ninjaProperties, lang);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            en-US                  | english
            en-CA                  | english
            en-UK                  | english
            de                     | deutsch
            de-DE                  | deutsch
            fr-FR                  | français
            da,fr-FR;q=0.8         | français
            da;q=0.9, fr-FR; q=0.8 | français
            de,fr-FR;q=0.8         | deutsch
            de;q=0.9, fr-FR; q=0.8 | deutsch
            fr                     | defaultlanguage
            """)
    void getWithLanguage(String language, String expected) {
        assertEquals(Optional.of(expected), messages.get("language", Optional.of(language)));
    }

    @Test
    void unknownKeyHasNoMessage() {
        assertEquals(Optional.empty(), messages.get("a_non_existing_key", Optional.of("fr")));
    }

    @ParameterizedTest(name = "accept {0}, result {1}, cookie {2}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', textBlock = """
            en-US |       |       | english  | this is the placeholder: test_parameter
            en-CA |       |       | english  | this is the placeholder: test_parameter
            en-UK |       |       | english  | this is the placeholder: test_parameter
            en-UK | de    |       | deutsch  | Toröööö - das ist der platzhalter: test_parameter
            en-UK | de-DE |       | deutsch  | Toröööö - das ist der platzhalter: test_parameter
            en-UK |       | fr-FR | français | c'est le placeholder: test_parameter
            en-UK | de-DE | fr-FR | deutsch  | Toröööö - das ist der platzhalter: test_parameter
            """)
    void resultThenCookieThenAcceptHeaderDecidesTheLanguage(String acceptLanguage, String resultLanguage,
            String cookieLanguage, String expected, String expectedWithParameter) {
        Optional<Result> result = requestWith(acceptLanguage, resultLanguage, cookieLanguage);

        assertEquals(Optional.of(expected), messages.get("language", context, result));
        assertEquals(Optional.of(expectedWithParameter),
                messages.get("message_with_placeholder", context, result, "test_parameter"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            en-US | this is the placeholder: test_parameter
            en-CA | this is the placeholder: test_parameter
            en-UK | this is the placeholder: test_parameter
            de    | Toröööö - das ist der platzhalter: test_parameter
            de-DE | Toröööö - das ist der platzhalter: test_parameter
            """)
    void getWithLanguageAndParameters(String language, String expected) {
        assertEquals(Optional.of(expected),
                messages.get("message_with_placeholder", Optional.of(language), "test_parameter"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '"', textBlock = """
            en-US | message_with_placeholder | default value                    | this is the placeholder: test_parameter
            fr-FR | message_with_placeholder | default value                    | c'est le placeholder: test_parameter
            fr-FR | i_do_not_exist           | c''est le message default: {0} | c'est le message default: test_parameter
            """)
    void getWithDefault(String language, String key, String defaultMessage, String expected) {
        assertEquals(expected, messages.getWithDefault(key, defaultMessage, Optional.of(language), "test_parameter"));

        when(context.getAcceptLanguage()).thenReturn(language);
        assertEquals(expected,
                messages.getWithDefault(key, defaultMessage, context, Optional.of(Results.ok()), "test_parameter"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '"', textBlock = """
            # falls back to the first application language
                  | that's a date: Jan 1, 1970
            en    | that's a date: Jan 1, 1970
            de    | das ist ein datum: 01.01.1970
            fr-FR | c'est la date: 1 janv. 1970
            """)
    void formatsADateForTheLanguage(String language, String expected) {
        assertEquals(Optional.of(expected),
                messages.get("message_with_placeholder_date", Optional.ofNullable(language), FIRST_OF_JANUARY_1970));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            en-US | english | this is the placeholder: {0}
            de    | deutsch | Toröööö - das ist der platzhalter: {0}
            """)
    void getAllWithLanguage(String language, String expectedLanguage, String expectedPlaceholder) {
        Messages messagesWithoutLang = new MessagesImpl(ninjaProperties, null);

        assertAllMessages(expectedLanguage, expectedPlaceholder, messagesWithoutLang.getAll(Optional.of(language)));
    }

    @ParameterizedTest(name = "accept {0}, result {1}, cookie {2}")
    @CsvSource(delimiter = '|', textBlock = """
            en-US |    |    | english | this is the placeholder: {0}
            en-US | de |    | deutsch | Toröööö - das ist der platzhalter: {0}
            en-US |    | en | english | this is the placeholder: {0}
            """)
    void getAllWithContextAndResult(String acceptLanguage, String resultLanguage, String cookieLanguage,
            String expectedLanguage, String expectedPlaceholder) {
        Optional<Result> result = requestWith(acceptLanguage, resultLanguage, cookieLanguage);

        assertAllMessages(expectedLanguage, expectedPlaceholder, messages.getAll(context, result));
    }

    @Test
    void correctParsingOfDelimitersInPropertiesFiles() {
        assertEquals(Optional.of("prop1, prop2, prop3"), messages.get("a_propert_with_commas", Optional.of("en-US")));
    }

    private Optional<Result> requestWith(String acceptLanguage, String resultLanguage, String cookieLanguage) {
        lenient().when(context.getAcceptLanguage()).thenReturn(acceptLanguage);
        if (cookieLanguage != null) {
            lenient().when(context.getCookie(anyString())).thenReturn(Cookie.builder("name", cookieLanguage).build());
        }
        Result result = Results.ok();
        if (resultLanguage != null) {
            lang.setLanguage(resultLanguage, result);
        }
        return Optional.of(result);
    }

    private static void assertAllMessages(
            String expectedLanguage, String expectedPlaceholder, Map<Object, Object> all) {
        assertThat(all, aMapWithSize(5));
        assertThat(all, hasKey("a_property_only_in_the_defaultLanguage"));
        assertThat(all, hasKey("a_propert_with_commas"));
        assertThat(all, hasEntry("language", expectedLanguage));
        assertThat(all, hasEntry("message_with_placeholder", expectedPlaceholder));
    }
}
