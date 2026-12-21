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

package ninja.params;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Stream;
import ninja.validation.Validation;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Named.named;
import static org.junit.jupiter.params.provider.Arguments.arguments;

@ExtendWith(MockitoExtension.class)
class ParamParsersTest {
    @Mock
    Validation validation;

    @ParameterizedTest(name = "{0} gives a {1}")
    @MethodSource
    void knowsItsParsedType(ParamParser<?> parser, Class<?> expectedType) {
        assertEquals(expectedType, parser.getParsedType());
    }

    static Stream<Arguments> knowsItsParsedType() {
        return Stream.of(
                parser(new ParamParsers.BooleanParamParser(), Boolean.class),
                parser(new ParamParsers.PrimitiveBooleanParamParser(), Boolean.class),
                parser(new ParamParsers.StringParamParser(), String.class),
                parser(new ParamParsers.EmptyStringParamParser(), String.class),
                parser(new ParamParsers.IntegerParamParser(), Integer.class),
                parser(new ParamParsers.PrimitiveIntegerParamParser(), Integer.class),
                parser(new ParamParsers.ShortParamParser(), Short.class),
                parser(new ParamParsers.PrimitiveShortParamParser(), Short.class),
                parser(new ParamParsers.LongParamParser(), Long.class),
                parser(new ParamParsers.PrimitiveLongParamParser(), Long.class),
                parser(new ParamParsers.FloatParamParser(), Float.class),
                parser(new ParamParsers.PrimitiveFloatParamParser(), Float.class),
                parser(new ParamParsers.DoubleParamParser(), Double.class),
                parser(new ParamParsers.PrimitiveDoubleParamParser(), Double.class),
                parser(new ParamParsers.UUIDParamParser(), UUID.class));
    }

    private static Arguments parser(ParamParser<?> parser, Class<?> expectedType) {
        return arguments(named(parser.getClass().getSimpleName(), parser), expectedType);
    }

    @ParameterizedTest
    @CsvSource(textBlock = """
            ,
            asdfasdf,
            123123,
            -,
            +,
            true,     true
            TRUE,     true
            false,    false
            FALSE,    false
            """)
    void parsesBooleans(String text, Boolean expected) {
        assertThat(parse(new ParamParsers.BooleanParamParser(), text), is(expected));
        assertThat(parse(new ParamParsers.PrimitiveBooleanParamParser(), text), is(Objects.requireNonNullElse(expected, false)));
    }

    @ParameterizedTest
    @CsvSource(textBlock = """
            ,         ,
            '',       ,         ''
            asdfasdf, asdfasdf, asdfasdf
            """)
    void parsesStrings(String text, String expected, String expectedWhenEmptyIsAllowed) {
        assertThat(parse(new ParamParsers.StringParamParser(), text), is(expected));
        assertThat(parse(new ParamParsers.EmptyStringParamParser(), text), is(expectedWhenEmptyIsAllowed));
    }

    /** A primitive cannot be null: what the boxed parser reads as null is 0 there. */
    @Retention(RetentionPolicy.RUNTIME)
    @ParameterizedTest
    @CsvSource(textBlock = """
            ,
            '',
            asdfasdf,
            0,        0
            000,      0
            123,      123
            -123,     -123
            """)
    @interface WholeNumberTest {
    }

    @Retention(RetentionPolicy.RUNTIME)
    @WholeNumberTest
    @CsvSource(textBlock = """
            0.1,      0.1
            123.1,    123.1
            -123.1,   -123.1
            """)
    @interface DecimalNumberTest {
    }

    @WholeNumberTest
    void parsesIntegers(String text, Integer expected) {
        assertThat(parse(new ParamParsers.IntegerParamParser(), text), is(expected));
        assertThat(parse(new ParamParsers.PrimitiveIntegerParamParser(), text), is(Objects.requireNonNullElse(expected, 0)));
    }

    @WholeNumberTest
    void parsesShorts(String text, Short expected) {
        assertThat(parse(new ParamParsers.ShortParamParser(), text), is(expected));
        assertThat(parse(new ParamParsers.PrimitiveShortParamParser(), text), is(Objects.requireNonNullElse(expected, (short) 0)));
    }

    @WholeNumberTest
    void parsesLongs(String text, Long expected) {
        assertThat(parse(new ParamParsers.LongParamParser(), text), is(expected));
        assertThat(parse(new ParamParsers.PrimitiveLongParamParser(), text), is(Objects.requireNonNullElse(expected, 0L)));
    }

    @DecimalNumberTest
    void parsesFloats(String text, Float expected) {
        assertThat(parse(new ParamParsers.FloatParamParser(), text), is(expected));
        assertThat(parse(new ParamParsers.PrimitiveFloatParamParser(), text), is(Objects.requireNonNullElse(expected, 0F)));
    }

    @DecimalNumberTest
    void parsesDoubles(String text, Double expected) {
        assertThat(parse(new ParamParsers.DoubleParamParser(), text), is(expected));
        assertThat(parse(new ParamParsers.PrimitiveDoubleParamParser(), text), is(Objects.requireNonNullElse(expected, 0D)));
    }

    @ParameterizedTest
    @CsvSource(textBlock = """
            ,
            '',
            asdfasdf,
            fe45481f-ed31-40e4-9bca-9cec383302c2, fe45481f-ed31-40e4-9bca-9cec383302c2
            """)
    void parsesUuids(String text, UUID expected) {
        assertThat(parse(new ParamParsers.UUIDParamParser(), text), is(expected));
    }

    private <T> T parse(ParamParser<T> parser, String text) {
        return parser.parseParameter("param1", text, validation);
    }
}
