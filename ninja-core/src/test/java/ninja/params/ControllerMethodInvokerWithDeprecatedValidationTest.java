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

import com.google.inject.AbstractModule;
import com.google.inject.Guice;
import com.google.inject.Inject;
import com.google.inject.multibindings.Multibinder;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.lang.reflect.Method;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;
import javax.validation.constraints.Max;
import javax.validation.constraints.Min;
import javax.validation.constraints.Pattern;
import javax.validation.constraints.Size;
import ninja.Context;
import ninja.Result;
import ninja.RoutingException;
import ninja.exceptions.BadRequestException;
import ninja.i18n.Lang;
import ninja.i18n.LangImpl;
import ninja.session.FlashScope;
import ninja.session.Session;
import ninja.utils.NinjaConstant;
import ninja.utils.NinjaMode;
import ninja.utils.NinjaProperties;
import ninja.utils.NinjaPropertiesImpl;
import ninja.validation.*;
import org.joda.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.arrayContaining;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * ControllerMethodInvokerTest.
 */
@ExtendWith(MockitoExtension.class)
class ControllerMethodInvokerWithDeprecatedValidationTest {
    private static final Date FIFTEENTH_OF_JANUARY = new LocalDateTime(2015, 1, 15, 0, 0).toDate();

    @Mock
    private MockController mockController;

    @Mock
    private Context context;

    @Mock
    private Session session;

    @Mock
    private FlashScope flash;

    private NinjaProperties ninjaProperties;

    private Lang lang;

    private Validation validation;

    @BeforeEach
    void setUp() {
        ninjaProperties = spy(NinjaPropertiesImpl.builder().withMode(NinjaMode.test).build());
        lang = new LangImpl(ninjaProperties);
        validation = new ValidationImpl();

        lenient().when(context.getSession()).thenReturn(session);
        lenient().when(context.getFlashScope()).thenReturn(flash);
        lenient().when(context.getValidation()).thenReturn(validation);
    }

    @Test
    void noParameterMethodShouldBeInvoked() {
        create("noParameter").invoke(mockController, context);
        verify(mockController).noParameter();
    }

    @Test
    void contextShouldBePassed() {
        create("context").invoke(mockController, context);
        verify(mockController).context(context);
    }

    @Test
    void sessionShouldBePassed() {
        create("session").invoke(mockController, context);
        verify(mockController).session(session);
    }

    @Test
    void flashArgumentShouldBePassed() {
        create("flash").invoke(mockController, context);
        verify(mockController).flash(flash);
    }

    @ParameterizedTest(name = "{0} with {1}")
    @MethodSource
    void convertsTheParameter(String method, String value, Consumer<MockController> expectedCall, Object[] parsers) {
        when(context.getParameter("param1")).thenReturn(value);

        create(method, parsers).invoke(mockController, context);

        expectedCall.accept(verify(mockController));
        assertFalse(validation.hasViolations());
    }

    static Stream<Arguments> convertsTheParameter() {
        return Stream.of(
                call("param", "value", controller -> controller.param("value")),
                call("integerParam", "20", controller -> controller.integerParam(20)),
                call("integerParam", null, controller -> controller.integerParam(null)),
                call("intParam", "20", controller -> controller.intParam(20)),
                call("intParam", null, controller -> controller.intParam(0)),
                call("shortParam", "20", controller -> controller.shortParam((short) 20)),
                call("shortParam", null, controller -> controller.shortParam(null)),
                call("primShortParam", "20", controller -> controller.primShortParam((short) 20)),
                call("primShortParam", null, controller -> controller.primShortParam((short) 0)),
                call("characterParam", "ABC", controller -> controller.characterParam('A')),
                call("characterParam", null, controller -> controller.characterParam(null)),
                call("charParam", "ABC", controller -> controller.charParam('A')),
                call("charParam", null, controller -> controller.charParam('\0')),
                call("byteParam", "20", controller -> controller.byteParam((byte) 20)),
                call("byteParam", null, controller -> controller.byteParam(null)),
                call("primByteParam", "20", controller -> controller.primByteParam((byte) 20)),
                call("primByteParam", null, controller -> controller.primByteParam((byte) 0)),
                call("booleanParam", "true", controller -> controller.booleanParam(true)),
                call("booleanParam", null, controller -> controller.booleanParam(null)),
                call("primBooleanParam", "true", controller -> controller.primBooleanParam(true)),
                call("primBooleanParam", null, controller -> controller.primBooleanParam(false)),
                call("longParam", "20", controller -> controller.longParam(20L)),
                call("longParam", null, controller -> controller.longParam(null)),
                call("primLongParam", "20", controller -> controller.primLongParam(20)),
                call("primLongParam", null, controller -> controller.primLongParam(0)),
                call("floatParam", "3.14", controller -> controller.floatParam(3.14f)),
                call("floatParam", null, controller -> controller.floatParam(null)),
                call("primFloatParam", "3.14", controller -> controller.primFloatParam(3.14f)),
                call("primFloatParam", null, controller -> controller.primFloatParam(0)),
                call("doubleParam", "3.14", controller -> controller.doubleParam(3.14)),
                call("doubleParam", null, controller -> controller.doubleParam(null)),
                call("primDoubleParam", "3.14", controller -> controller.primDoubleParam(3.14)),
                call("primDoubleParam", null, controller -> controller.primDoubleParam(0)),
                call("enumParam", "Red", controller -> controller.enumParam(Rainbow.Red)),
                call("enumParam", "red", controller -> controller.enumParam(Rainbow.Red)),
                call("enumParam", null, controller -> controller.enumParam(null)),
                call("enumCsvParam", "Red", controller -> controller.enumCsvParam(new Rainbow[] {Rainbow.Red})),
                call("enumCsvParam", "Red,Orange,Yellow", controller -> controller.enumCsvParam(new Rainbow[] {Rainbow.Red, Rainbow.Orange, Rainbow.Yellow})),
                call("enumCsvParam", "", controller -> controller.enumCsvParam(null)),
                call("dateParam", "15/01/2015", controller -> controller.dateParam(FIFTEENTH_OF_JANUARY), DateParamParser.class),
                call("dateParamWithOptional", "15/01/2015", controller -> controller.dateParamWithOptional(Optional.of(FIFTEENTH_OF_JANUARY)), DateParamParser.class),
                call("dateParam", null, controller -> controller.dateParam(null), DateParamParser.class),
                call("dateParamWithOptional", null, controller -> controller.dateParamWithOptional(Optional.empty()), DateParamParser.class),
                call("needingInjectionParamParser", "hello", controller -> controller.needingInjectionParamParser(new Dep("hello_hello")), NeedingInjectionParamParser.class),
                call("required", "value", controller -> controller.required("value")),
                call("optionalParam", "value", controller -> controller.optionalParam(Optional.of("value"))),
                call("optionalParam", null, controller -> controller.optionalParam(Optional.empty())),
                call("optionalIntegerParam", "1", controller -> controller.optionalIntegerParam(Optional.of(1))),
                call("optionalIntegerParam", null, controller -> controller.optionalIntegerParam(Optional.empty())),
                call("optionalLongParam", "1", controller -> controller.optionalLongParam(Optional.of(1L))),
                call("optionalLongParam", null, controller -> controller.optionalLongParam(Optional.empty())),
                call("optionalShortParam", "1", controller -> controller.optionalShortParam(Optional.of((short) 1))),
                call("optionalShortParam", null, controller -> controller.optionalShortParam(Optional.empty())),
                call("optionalEnumParam", "red", controller -> controller.optionalEnumParam(Optional.of(Rainbow.Red))),
                call("optionalEnumParam", null, controller -> controller.optionalEnumParam(Optional.empty())),
                call("optionalEnumArrayParam", null, controller -> controller.optionalEnumArrayParam(Optional.empty())),
                call("optionalDateParam", "15/01/2015", controller -> controller.optionalDateParam(Optional.of(FIFTEENTH_OF_JANUARY)), DateParamParser.class),
                call("optionalDateParam", null, controller -> controller.optionalDateParam(Optional.empty()), DateParamParser.class));
    }

    @Test
    void pathParamAnnotatedArgumentShouldBePassed() {
        when(context.getPathParameter("param1")).thenReturn("value");
        create("pathParam").invoke(mockController, context);
        verify(mockController).pathParam("value");
    }

    @Test
    void sessionParamAnnotatedArgumentShouldBePassed() {
        when(session.get("param1")).thenReturn("value");
        create("sessionParam").invoke(mockController, context);
        verify(mockController).sessionParam("value");
    }

    @Test
    void attributeAnnotatedArgumentShouldBePassed() {
        Dep dep = new Dep("dep");
        when(context.getAttribute("param1", Dep.class)).thenReturn(dep);
        create("attribute").invoke(mockController, context);
        verify(mockController).attribute(dep);
    }

    @Test
    void headerAnnotatedArgumentShouldBePassed() {
        when(context.getHeader("param1")).thenReturn("value");
        create("header").invoke(mockController, context);
        verify(mockController).header("value");
    }

    @Test
    void headerAnnotatedArgumentShouldHandleNull() {
        when(context.getHeader("param1")).thenReturn(null);
        create("header").invoke(mockController, context);
        verify(mockController).header(null);
    }

    @Test
    void headersAnnotatedArgumentShouldReturnNull() {
        when(context.getHeaders("param1")).thenReturn(List.of());
        create("headers").invoke(mockController, context);
        verify(mockController).headers(null);
    }

    @Test
    void headersAnnotatedArgumentShouldBePassed() {
        when(context.getHeaders("param1")).thenReturn(List.of("a", "b", "c"));
        create("headers").invoke(mockController, context);
        verify(mockController).headers(new String[] {"a", "b", "c"});
    }

    @Test
    void headersAnnotatedArgumentShouldHandleNull() {
        create("headers").invoke(mockController, context);
        verify(mockController).headers(null);
    }

    @ParameterizedTest(name = "{0} with {1}")
    @MethodSource
    void reportsAParameterThatIsMissingOrCannotBeConverted(
            String method, String value, Consumer<MockController> expectedCall, Object[] parsers) {
        when(context.getParameter("param1")).thenReturn(value);

        create(method, parsers).invoke(mockController, context);

        expectedCall.accept(verify(mockController));
        assertTrue(validation.hasFieldViolation("param1"));
    }

    static Stream<Arguments> reportsAParameterThatIsMissingOrCannotBeConverted() {
        return Stream.of(
                call("integerParam", "blah", controller -> controller.integerParam(null)),
                call("intParam", "blah", controller -> controller.intParam(0)),
                call("shortParam", "blah", controller -> controller.shortParam(null)),
                call("primShortParam", "blah", controller -> controller.primShortParam((short) 0)),
                call("byteParam", "blah", controller -> controller.byteParam(null)),
                call("primByteParam", "blah", controller -> controller.primByteParam((byte) 0)),
                call("longParam", "blah", controller -> controller.longParam(null)),
                call("primLongParam", "blah", controller -> controller.primLongParam(0L)),
                call("floatParam", "blah", controller -> controller.floatParam(null)),
                call("primFloatParam", "blah", controller -> controller.primFloatParam(0)),
                call("doubleParam", "blah", controller -> controller.doubleParam(null)),
                call("primDoubleParam", "blah", controller -> controller.primDoubleParam(0)),
                call("enumParam", "blah", controller -> controller.enumParam(null)),
                call("enumCsvParam", "White,Black", controller -> controller.enumCsvParam(null)),
                call("dateParam", "blah", controller -> controller.dateParam(null), DateParamParser.class),
                call("required", null, controller -> controller.required(null)));
    }

    private static Arguments call(String method, String value, Consumer<MockController> expectedCall, Object... parsers) {
        return arguments(method, value, expectedCall, parsers);
    }

    @ParameterizedTest(name = "{0} with {1}")
    @CsvSource(textBlock = """
            booleanParam,
            booleanParam, test
            sessionParam,
            attribute,
            header,
            param,
            integerParam,
            longParam,
            shortParam,
            enumParam,
            enumArrayParam,
            body,
            """)
    void strictModeRejectsAMissingOrWrongValue(String method, String value) {
        useStrictMode();
        // most of these read the session, a header, the body and so on, which are all missing here
        lenient().when(context.getParameter("param1")).thenReturn(value);
        ControllerMethodInvoker invoker = create(method);

        assertThrows(BadRequestException.class, () -> invoker.invoke(mockController, context));
    }

    @Test
    void strictModeRejectsAMissingDate() {
        useStrictMode();
        when(context.getParameter("param1")).thenReturn(null);
        ControllerMethodInvoker invoker = create("dateParam", DateParamParser.class);

        assertThrows(BadRequestException.class, () -> invoker.invoke(mockController, context));
    }

    @ParameterizedTest
    @CsvSource({"test,", "true, true", "false, false"})
    void strictModeAcceptsAWrongValueForAnOptional(String value, Boolean expected) {
        useStrictMode();
        when(context.getParameter("param1")).thenReturn(value);

        create("booleanParamWithOptional").invoke(mockController, context);

        verify(mockController).booleanParamWithOptional(Optional.ofNullable(expected));
    }

    @Test
    void enumArrayParamSingleShouldBeParsed() {
        when(context.getParameterValues("param1")).thenReturn(List.of("Blue"));
        create("enumArrayParam").invoke(mockController, context);
        verify(mockController).enumArrayParam(new Rainbow[] {Rainbow.Blue});
    }

    @Test
    void enumArrayParamMultipleShouldBeParsed() {
        when(context.getParameterValues("param1")).thenReturn(List.of("Blue", "Indigo", "Violet"));
        create("enumArrayParam").invoke(mockController, context);
        verify(mockController).enumArrayParam(new Rainbow[] {Rainbow.Blue, Rainbow.Indigo, Rainbow.Violet});
    }

    @Test
    void enumArrayParamShouldReturnNull() {
        when(context.getParameterValues("param1")).thenReturn(List.of());
        create("enumArrayParam").invoke(mockController, context);
        verify(mockController).enumArrayParam(null);
        assertFalse(validation.hasFieldViolation("param1"));
    }

    @Test
    void enumArrayParamValidationShouldWork() {
        when(context.getParameterValues("param1")).thenReturn(List.of("White", "Black"));
        create("enumArrayParam").invoke(mockController, context);
        verify(mockController).enumArrayParam(null);
        assertTrue(validation.hasFieldViolation("param1"));
    }

    @Test
    void needingInjectionParamParserArray() {
        when(context.getParameterValues("param1")).thenReturn(List.of("hello1", "hello2"));
        create("needingInjectionParamParserArray", NeedingInjectionParamParser.class).invoke(mockController, context);
        verify(mockController).needingInjectionParamParserArray(new Dep[] { new Dep("hello_hello1"), new Dep("hello_hello2") });
    }

    @Test
    void customArgumentExtractorWithNoArgsShouldBeInstantiated() {
        create("noArgArgumentExtractor").invoke(mockController, context);
        verify(mockController).noArgArgumentExtractor("noargs");
    }

    @Test
    void customArgumentExtractorWithClassArgShouldBeInstantiated() {
        create("classArgArgumentExtractor").invoke(mockController, context);
        verify(mockController).classArgArgumentExtractor("java.lang.String");
    }

    @Test
    void customArgumentExtractorWithGuiceShouldBeInstantiated() {
        create("guiceArgumentExtractor", new Dep("dep")).invoke(mockController, context);
        verify(mockController).guiceArgumentExtractor("dep:bar:java.lang.String");
    }

    @Test
    void customArgumentExtractorWithOptionalAndGuiceShouldBeInstantiated() {
        create("guiceArgumentExtractorWithOptional", new Dep("dep")).invoke(mockController, context);
        verify(mockController).guiceArgumentExtractorWithOptional(Optional.of("dep:bar:java.lang.String"));
    }

    @Test
    void multipleDifferentExtractorsShouldWorkFine() {
        when(context.getParameter("param1")).thenReturn("value");
        when(context.getPathParameter("param2")).thenReturn("20");
        create("multiple").invoke(mockController, context);
        verify(mockController).multiple("value", 20, context, session);
    }

    @Test
    void optionalSessionParam() {
        when(session.get("param1")).thenReturn("value");
        create("optionalSessionParam").invoke(mockController, context);
        verify(mockController).optionalSessionParam(Optional.of("value"));
    }

    @Test
    void optionalSessionParamEmpty() {
        when(session.get("param1")).thenReturn(null);
        create("optionalSessionParam").invoke(mockController, context);
        verify(mockController).optionalSessionParam(Optional.empty());
    }

    @Test
    void optionalAttribute() {
        Dep dep = new Dep("dep");
        when(context.getAttribute("param1", Dep.class)).thenReturn(dep);
        create("optionalAttribute").invoke(mockController, context);
        verify(mockController).optionalAttribute(Optional.of(dep));
    }

    @Test
    void optionalAttributeEmpty() {
        when(context.getAttribute("param1", Dep.class)).thenReturn(null);
        create("optionalAttribute").invoke(mockController, context);
        verify(mockController).optionalAttribute(Optional.empty());
    }

    @Test
    void optionalHeader() {
        when(context.getHeader("param1")).thenReturn("value");
        create("optionalHeader").invoke(mockController, context);
        verify(mockController).optionalHeader(Optional.of("value"));
    }

    @Test
    void optionalHeaderEmpty() {
        when(context.getHeader("param1")).thenReturn(null);
        create("optionalHeader").invoke(mockController, context);
        verify(mockController).optionalHeader(Optional.empty());
    }

    @Test
    void optionalEnumArrayParam(@Captor ArgumentCaptor<Optional<Rainbow[]>> captor) {
        when(context.getParameter("param1")).thenReturn("Red,Orange,Yellow");

        create("optionalEnumArrayParam").invoke(mockController, context);

        // equals of an Optional does not look into an array
        verify(mockController).optionalEnumArrayParam(captor.capture());
        assertThat(captor.getValue().get(), arrayContaining(Rainbow.Red, Rainbow.Orange, Rainbow.Yellow));
    }

    @Test
    void optionalBody() {
        Object body = new Object();
        when(context.parseBody(Object.class)).thenReturn(body);
        create("optionalBody").invoke(mockController, context);
        verify(mockController).optionalBody(Optional.of(body));
    }

    @Test
    void optionalBodyEmpty() {
        when(context.parseBody(Object.class)).thenReturn(null);
        create("optionalBody").invoke(mockController, context);
        verify(mockController).optionalBody(Optional.empty());
    }

    @Test
    void validationShouldBeAppliedInCorrectOrderPreFail() {
        create("requiredInt").invoke(mockController, context);
        verify(mockController).requiredInt(0);
        assertTrue(validation.hasFieldViolation("param1"));
        assertEquals(1, validation.getFieldViolations("param1").size());
        assertEquals("validation.required.violation", validation.getFieldViolations("param1").get(0).constraintViolation.getMessageKey());
    }

    @Test
    void validationWithOptionalShouldBeAppliedInCorrectOrderPreFail() {
        create("requiredIntWithOptional").invoke(mockController, context);
        verify(mockController).requiredIntWithOptional(Optional.empty());
        assertTrue(validation.hasFieldViolation("param1"));
    }

    @Test
    void validationShouldBeAppliedInCorrectOrderPostFail() {
        when(context.getParameter("param1")).thenReturn("5");
        create("requiredInt").invoke(mockController, context);
        verify(mockController).requiredInt(5);
        assertTrue(validation.hasFieldViolation("param1"));
        assertEquals(1, validation.getFieldViolations("param1").size());
        assertEquals("validation.number.min.violation", validation.getFieldViolations("param1").get(0).constraintViolation.getMessageKey());
    }

    @Test
    void validationWithOptionalShouldBeAppliedInCorrectOrderPostFail() {
        when(context.getParameter("param1")).thenReturn("5");
        create("requiredIntWithOptional").invoke(mockController, context);
        verify(mockController).requiredIntWithOptional(Optional.of(5));
        assertTrue(validation.hasFieldViolation("param1"));
    }

    @Test
    void validationShouldBeAppliedInCorrectOrderPass() {
        when(context.getParameter("param1")).thenReturn("20");
        create("requiredInt").invoke(mockController, context);
        verify(mockController).requiredInt(20);
        assertFalse(validation.hasViolations());
    }

    @Test
    void validationWithOptionalShouldBeAppliedInCorrectOrderPass() {
        when(context.getParameter("param1")).thenReturn("20");
        create("requiredIntWithOptional").invoke(mockController, context);
        verify(mockController).requiredIntWithOptional(Optional.of(20));
        assertFalse(validation.hasViolations());
    }

    @ParameterizedTest
    @ValueSource(strings = {"badValidator", "badValidatorWithOptional", "tooManyBodies", "needingInjectionParamParser"})
    void methodThatCannotBeCalledIsRejected(String method) {
        assertThrows(RoutingException.class, () -> create(method));
    }

    @Test
    void bodyShouldBeParsedIntoLeftOverParameter() {
        Object body = new Object();
        when(context.parseBody(Object.class)).thenReturn(body);
        create("body").invoke(mockController, context);
        verify(mockController).body(body);
    }

    @Test
    void bodyWithOptionalShouldBeParsedIntoLeftOverParameter() {
        Object body = new Object();
        when(context.parseBody(Object.class)).thenReturn(body);
        create("bodyWithOptional").invoke(mockController, context);
        verify(mockController).bodyWithOptional(Optional.of(body));
    }

    @Test
    void bodyWithOptionalShouldBeEmptyIfNoBodyPresent() {
        when(context.parseBody(Object.class)).thenReturn(null);
        create("bodyWithOptional").invoke(mockController, context);
        verify(mockController).bodyWithOptional(Optional.empty());
    }

    @Retention(RetentionPolicy.RUNTIME)
    @ParameterizedTest
    @ValueSource(strings = {"JSR303Validation", "JSR303ValidationWithOptional"})
    @interface DtoMethodTest {
    }

    @DtoMethodTest
    void validDtoHasNoViolations(String method) {
        invokeWithDto(method, buildDto("regex", "length", 5));

        assertFalse(validation.hasViolations());
    }

    @DtoMethodTest
    void reportsAViolationOfTheRegex(String method) {
        invokeWithDto(method, buildDto("regex!!!", "length", 5));

        assertTrue(validation.hasBeanViolation("regex"));
        assertEquals(List.of("regex"), violatedFields());
    }

    @DtoMethodTest
    void reportsAViolationOfTheLength(String method) {
        invokeWithDto(method, buildDto("regex", "length - too long", 5));

        assertTrue(validation.hasBeanViolation("length"));
        assertEquals(List.of("length"), violatedFields());
    }

    @DtoMethodTest
    void reportsAViolationOfTheRange(String method) {
        invokeWithDto(method, buildDto("regex", "length", 25));

        assertTrue(validation.hasBeanViolation("range"));
        assertEquals(List.of("range"), violatedFields());
    }

    @ParameterizedTest
    @CsvSource(textBlock = """
            JSR303Validation,             fr, la taille doit être entre 5 et 10
            JSR303ValidationWithOptional, fr, la taille doit être entre 5 et 10
            JSR303Validation,             en, size must be between 5 and 10
            JSR303ValidationWithOptional, en, size must be between 5 and 10
            """)
    void translatesTheViolation(String method, String language, String expectedMessage) {
        when(context.getAcceptLanguage()).thenReturn(language);

        invokeWithDto(method, buildDto("regex", "length - too long", 5));

        assertEquals(1, validation.getBeanViolations().size());
        assertEquals(expectedMessage, validation.getBeanViolations().get(0).constraintViolation.getMessageKey());
    }

    @DtoMethodTest
    void reportsAViolationOfEveryField(String method) {
        invokeWithDto(method, buildDto("regex!!!", "length is now tooooo loooong", 25));

        assertThat(violatedFields(), containsInAnyOrder("regex", "length", "range"));
    }

    @DtoMethodTest
    void reportsBothViolationsOfAField(String method) {
        invokeWithDto(method, buildDto("regex!!! which is also too long", "length", 5));

        assertEquals(List.of("regex", "regex"), violatedFields());
        assertEquals(2, validation.getBeanViolations().stream().map(violation -> violation.constraintViolation.getMessageKey()).distinct().count());
    }

    @DtoMethodTest
    void missingDtoHasNoViolations(String method) {
        invokeWithDto(method, null);

        assertFalse(validation.hasViolations());
    }

    @Test
    void missingDtoViolatesRequired() {
        invokeWithDto("JSR303ValidationWithRequired", null);

        assertTrue(validation.hasViolations());
    }

    private void useStrictMode() {
        when(ninjaProperties.getBooleanWithDefault(NinjaConstant.NINJA_STRICT_ARGUMENT_EXTRACTORS, false)).thenReturn(true);
    }

    private void invokeWithDto(String method, Dto dto) {
        when(context.parseBody(Dto.class)).thenReturn(dto);
        create(method, lang).invoke(mockController, context);
    }

    private List<String> violatedFields() {
        return validation.getBeanViolations().stream().map(violation -> violation.field).toList();
    }

    private Dto buildDto(String regex, String length, int range) {
        Dto dto = new Dto();
        dto.regex = regex;
        dto.length = length;
        dto.range = range;
        return dto;
    }

    private ControllerMethodInvoker create(String methodName, final Object... toBind) {
        Method method = null;
        for (Method m : MockController.class.getMethods()) {
            if (m.getName().equals(methodName)) {
                method = m;
                break;
            }
        }
        return ControllerMethodInvoker.build(method, method, Guice.createInjector(new AbstractModule() {
            @Override
            protected void configure() {
                Multibinder<ParamParser> parsersBinder = Multibinder.newSetBinder(binder(), ParamParser.class);

                bind(NinjaProperties.class).toInstance(ninjaProperties);

                for (Object o : toBind) {
                    if(o instanceof Class && ParamParser.class.isAssignableFrom((Class) o)) {
                        parsersBinder.addBinding().to((Class<? extends ParamParser>) o);
                    } else {
                        bind((Class<Object>) o.getClass()).toInstance(o);
                    }
                }
            }
        }), ninjaProperties);
    }

    public enum Rainbow {
        Red, Orange, Yellow, Green, Blue, Indigo, Violet
    }

    // Custom argument extractors for testing different instantiation paths

    public interface MockController {
        public Result noParameter();

        public Result context(Context context);

        public Result session(Session session);

        public Result flash(FlashScope flash);

        public Result param(@Param("param1") String param1);

        public Result pathParam(@PathParam("param1") String param1);

        public Result sessionParam(@SessionParam("param1") String param1);

        public Result attribute(@Attribute("param1") Dep param1);

        public Result header(@Header("param1") String param1);

        public Result headers(@Headers("param1") String[] param1);

        public Result integerParam(@Param("param1") Integer param1);

        public Result intParam(@Param("param1") int param1);

        public Result shortParam(@Param("param1") Short param1);

        public Result primShortParam(@Param("param1") short param1);

        public Result characterParam(@Param("param1") Character param1);

        public Result charParam(@Param("param1") char param1);

        public Result byteParam(@Param("param1") Byte param1);

        public Result primByteParam(@Param("param1") byte param1);

        public Result booleanParam(@Param("param1") Boolean param1);

        public Result booleanParamWithOptional(@Param("param1") Optional<Boolean> param1);

        public Result primBooleanParam(@Param("param1") boolean param1);

        public Result longParam(@Param("param1") Long param1);

        public Result primLongParam(@Param("param1") long param1);

        public Result floatParam(@Param("param1") Float param1);

        public Result primFloatParam(@Param("param1") float param1);

        public Result doubleParam(@Param("param1") Double param1);

        public Result primDoubleParam(@Param("param1") double param1);

        public Result enumParam(@Param("param1") Rainbow param1);

        public Result enumCsvParam(@Param("param1") Rainbow[] param1);

        public Result enumArrayParam(@Params("param1") Rainbow[] param1);

        public Result noArgArgumentExtractor(@NoArg String param1);

        public Result classArgArgumentExtractor(@ClassArg String param1);

        public Result guiceArgumentExtractor(@GuiceAnnotation(foo = "bar") String param1);

        public Result guiceArgumentExtractorWithOptional(@GuiceAnnotation(foo = "bar") Optional<String> param1);

        public Result multiple(@Param("param1") String param1, @PathParam("param2") int param2,
                               Context context, Session session);

        public Result required(@Param("param1") @Required String param1);

        public Result optionalSessionParam(@SessionParam("param1") Optional<String> param1);

        public Result optionalAttribute(@Attribute("param1") Optional<Dep> param1);

        public Result optionalHeader(@Header("param1") Optional<String> param1);

        public Result optionalHeaders(@Headers("param1") Optional<String[]> param1);

        public Result optionalParam(@Param("param1") Optional<String> param1);

        public Result optionalIntegerParam(@Param("param1") Optional<Integer> param1);

        public Result optionalLongParam(@Param("param1") Optional<Long> param1);

        public Result optionalShortParam(@Param("param1") Optional<Short> param1);

        public Result optionalEnumParam(@Param("param1") Optional<Rainbow> param1);

        public Result optionalEnumArrayParam(@Param("param1") Optional<Rainbow[]> param1);

        public Result optionalDateParam(@Param("param1") Optional<Date> param1);

        public Result optionalBody(Optional<Object> body);

        public Result requiredInt(@Param("param1") @Required @NumberValue(min = 10) int param1);

        public Result requiredIntWithOptional(@Param("param1") @Required @NumberValue(min = 10) Optional<Integer> param1);

        public Result badValidator(@Param("param1") @NumberValue(min = 10) String param1);

        public Result badValidatorWithOptional(@Param("param1") @NumberValue(min = 10) Optional<String> param1);

        public Result body(Object body);

        public Result bodyWithOptional(Optional<Object> body);

        public Result tooManyBodies(Object body1, Object body2);

        public Result JSR303Validation(@JSR303Validation Dto dto, Validation validation);

        public Result JSR303ValidationWithOptional(@JSR303Validation Optional<Dto> dto, Validation validation);

        public Result JSR303ValidationWithRequired(@Required @JSR303Validation Dto dto, Validation validation);

        public Result dateParam(@Param("param1") Date param1);

        public Result dateParamWithOptional(@Param("param1") Optional<Date> param1);

        public Result needingInjectionParamParser(@Param("param1") Dep param1);

        public Result needingInjectionParamParserArray(@Params("param1") Dep[] paramsArray);
    }

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.PARAMETER)
    @WithArgumentExtractor(NoArgArgumentExtractor.class)
    public @interface NoArg {
    }

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.PARAMETER)
    @WithArgumentExtractor(ClassArgArgumentExtractor.class)
    public @interface ClassArg {
    }

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.PARAMETER)
    @WithArgumentExtractor(GuiceArgumentExtractor.class)
    public @interface GuiceAnnotation {
        String foo();
    }

    public static class NoArgArgumentExtractor implements ArgumentExtractor<String> {
        @Override
        public String extract(Context context) {
            return "noargs";
        }

        @Override
        public Class<String> getExtractedType() {
            return String.class;
        }

        @Override
        public String getFieldName() {
            return null;
        }
    }

    public static class ClassArgArgumentExtractor implements ArgumentExtractor<String> {
        private final Class<?> clazz;

        public ClassArgArgumentExtractor(Class<?> clazz) {
            this.clazz = clazz;
        }

        @Override
        public String extract(Context context) {
            return clazz.getName();
        }

        @Override
        public Class<String> getExtractedType() {
            return String.class;
        }

        @Override
        public String getFieldName() {
            return null;
        }
    }

    public static class DateParamParser implements ParamParser<Date> {
        public static final String DATE_FORMAT = "dd/MM/yyyy";

        public static final String KEY = "validation.is.date.violation";

        public static final String MESSAGE = "{0} must be a valid date";

        @Override
        public Date parseParameter(String field, String parameterValue, Validation validation) {
            try {
                return parameterValue == null ? null : new SimpleDateFormat(DATE_FORMAT).parse(parameterValue);
            } catch(ParseException e) {
                validation.addFieldViolation(field, ConstraintViolation.createForFieldWithDefault(
                        KEY, field, MESSAGE, parameterValue));
                return null;
            }
        }

        @Override
        public Class<Date> getParsedType() {
            return Date.class;
        }
    }

    public static class NeedingInjectionParamParser implements ParamParser<Dep> {
        // In a real application, you can also use @Named as each properties is binded by its name
        @Inject
        NinjaProperties properties;

        @Override
        public Dep parseParameter(String field, String parameterValue, Validation validation) {
            return new Dep(properties.get("needingInjectionParamParser.value") + "_" + parameterValue);
        }

        @Override
        public Class<Dep> getParsedType() {
            return Dep.class;
        }
    }

    /**
     * Argument extractor that has a complex constructor for Guice. It depends on some
     * other dependency (dep), plus the annotation that was on the parameter, and the
     * class of the parameter.
     */
    public static class GuiceArgumentExtractor implements ArgumentExtractor<String> {
        private final Dep dep;
        private final GuiceAnnotation annot;
        private final Class clazz;

        @Inject
        public GuiceArgumentExtractor(Dep dep, GuiceAnnotation annot, ArgumentClassHolder holder) {
            this.dep = dep;
            this.annot = annot;
            this.clazz = holder.getArgumentClass();
        }

        @Override
        public String extract(Context context) {
            return dep.value() + ":" + annot.foo() + ":" + clazz.getName();
        }

        @Override
        public Class<String> getExtractedType() {
            return String.class;
        }

        @Override
        public String getFieldName() {
            return null;
        }
    }

    public static class Dep {
        private final String value;

        public Dep(String value) {
            this.value = value;
        }

        public String value() {
            return value;
        }

        @Override
        public int hashCode() {
            final int prime = 31;
            int result = 1;
            result = prime * result + ((value == null) ? 0 : value.hashCode());
            return result;
        }

        @Override
        public boolean equals(Object obj) {
            if (this == obj)
                return true;
            if (obj == null)
                return false;
            if (getClass() != obj.getClass())
                return false;
            Dep other = (Dep) obj;
            if (value == null) {
                if (other.value != null)
                    return false;
            } else if (!value.equals(other.value))
                return false;
            return true;
        }
    }

    public class Dto {
        @Size(min = 1, max = 10)
        @Pattern(regexp = "[a-z]*")
        public String regex;

        @Size(min = 5, max = 10)
        public String length;

        @Min(value = 3)
        @Max(value = 10)
        public int range;
    }
}
