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

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Stream;
import ninja.Context;
import ninja.Cookie;
import ninja.Result;
import ninja.Results;
import ninja.utils.NinjaConstant;
import ninja.utils.NinjaProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LangImplTest {
    private static final String LANG_COOKIE = "NINJA_TEST" + NinjaConstant.LANG_COOKIE_SUFFIX;

    @Mock
    private NinjaProperties ninjaProperties;

    @Mock
    private Context context;

    @Nested
    class LanguageCookie {
        private Lang lang;

        @BeforeEach
        void setUp() {
            when(ninjaProperties.getStringArray(NinjaConstant.applicationLanguages)).thenReturn(new String[] {"en"});
            when(ninjaProperties.getOrDie(NinjaConstant.applicationCookiePrefix)).thenReturn("NINJA_TEST");
            lang = new LangImpl(ninjaProperties);
        }

        @Test
        void languageComesFromTheContextWhenTheResultHasNone() {
            when(context.getCookie(LANG_COOKIE)).thenReturn(Cookie.builder(LANG_COOKIE, "de").build());

            assertEquals(Optional.of("de"), lang.getLanguage(context, Optional.of(Results.ok())));
        }

        @Test
        void languageOfTheResultWins() {
            lenient().when(context.getCookie(LANG_COOKIE)).thenReturn(Cookie.builder(LANG_COOKIE, "de").build());
            Result result = Results.ok().addCookie(Cookie.builder(LANG_COOKIE, "en").build());

            assertEquals(Optional.of("en"), lang.getLanguage(context, Optional.of(result)));
        }

        @Test
        void changeLanguage() {
            Result result = lang.setLanguage("to", Results.noContent());

            assertEquals("to", result.getCookie(LANG_COOKIE).getValue());
            assertEquals(Result.SC_204_NO_CONTENT, result.getStatusCode());
        }

        @Test
        void clearLanguage() {
            Result result = Results.ok();

            lang.clearLanguage(result);

            assertEquals("", result.getCookie(LANG_COOKIE).getValue());
            assertEquals(0, result.getCookie(LANG_COOKIE).getMaxAge());
        }
    }

    @ParameterizedTest(name = "[{0}] supports {1}: {2}")
    @CsvSource(textBlock = """
            en,           en, true
            en,           de, false
            'en, de, se', en, true
            'en, de, se', de, true
            'en, de, se', se, true
            'en, de, se', tk, false
            """)
    void isLanguageDirectlySupportedByThisApplication(String applicationLanguages, String language, boolean expected) {
        when(ninjaProperties.getStringArray(NinjaConstant.applicationLanguages)).thenReturn(new String[] {"en"});
        when(ninjaProperties.getOrDie(NinjaConstant.applicationCookiePrefix)).thenReturn("NINJA_TEST");
        when(ninjaProperties.get(NinjaConstant.applicationLanguages)).thenReturn(applicationLanguages);

        assertEquals(expected, new LangImpl(ninjaProperties).isLanguageDirectlySupportedByThisApplication(language));
    }

    @ParameterizedTest
    @MethodSource
    void firstApplicationLanguageIsTheDefaultLocale(List<String> applicationLanguages, Locale expected) {
        when(ninjaProperties.getStringArray(NinjaConstant.applicationLanguages))
                .thenReturn(applicationLanguages.toArray(String[]::new));

        assertEquals(expected, new LangImpl(ninjaProperties).getLocaleFromStringOrDefault(Optional.empty()));
    }

    static Stream<Arguments> firstApplicationLanguageIsTheDefaultLocale() {
        return Stream.of(
                arguments(List.of("en"), Locale.ENGLISH),
                arguments(List.of("de", "en"), Locale.GERMAN),
                arguments(List.of("de-DE", "en"), Locale.GERMANY));
    }

    @Test
    void failsWithoutApplicationLanguages() {
        when(ninjaProperties.getStringArray(NinjaConstant.applicationLanguages)).thenReturn(new String[] {});

        assertThrows(IllegalStateException.class, () -> new LangImpl(ninjaProperties));
    }
}
