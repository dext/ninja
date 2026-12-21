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

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.Appender;
import freemarker.ext.beans.BeansWrapper;
import freemarker.ext.beans.StringModel;
import freemarker.template.SimpleScalar;
import freemarker.template.TemplateModel;
import freemarker.template.TemplateModelException;
import ninja.Context;
import ninja.Result;
import ninja.i18n.Messages;
import ninja.validation.ConstraintViolation;
import ninja.validation.IsInteger;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.*;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.equalTo;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 *
 * @author ra
 */
@ExtendWith(MockitoExtension.class)
class TemplateEngineFreemarkerI18nMethodTest {
    private static final Logger ROOT_LOGGER = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);

    @Mock
    private Context context;

    @Mock
    private Result result;

    @Mock
    private Messages messages;

    @Mock
    private Appender<ILoggingEvent> appender;

    @InjectMocks
    private TemplateEngineFreemarkerI18nMethod i18nMethod;

    @BeforeEach
    void addAppender() {
        ROOT_LOGGER.addAppender(appender);
    }

    @AfterEach
    void removeAppender() {
        ROOT_LOGGER.detachAppender(appender);
    }

    @Test
    void noKeyYieldsException() {
        assertThrows(TemplateModelException.class, () -> i18nMethod.exec(List.of()));
    }

    @Test
    void singleKeyWithValueWorks() throws Exception {
        when(messages.get("my.message.key", context, Optional.of(result)))
                .thenReturn(Optional.of("This simulates the translated message!"));

        assertThat(translate(new SimpleScalar("my.message.key")), equalTo("This simulates the translated message!"));
        verifyNothingIsLogged();
    }

    @Test
    void singleKeyWithMissingValueReturnsDefaultKey() throws Exception {
        when(messages.get("my.message.key", context, Optional.of(result))).thenReturn(Optional.empty());

        assertThat(translate(new SimpleScalar("my.message.key")), equalTo("my.message.key"));
        verify(appender).doAppend(any());
    }

    @Test
    void keyWithPlaceholderWorks() throws Exception {
        when(messages.get(eq("my.message.key"), eq(context), eq(Optional.of(result)), any(Object.class)))
                .thenReturn(Optional.of("This simulates the translated message number 1000!"));

        assertThat(translate(new SimpleScalar("my.message.key"), new SimpleScalar("1000")),
                equalTo("This simulates the translated message number 1000!"));
        verifyNothingIsLogged();
    }

    @Test
    void keyWithPlaceholderReturnsDefaultKeyWhenKeyCannotBeFound() throws Exception {
        when(messages.get(eq("my.message.key"), eq(context), eq(Optional.of(result)), any(Object.class)))
                .thenReturn(Optional.empty());

        assertThat(translate(new SimpleScalar("my.message.key"), new SimpleScalar("1000")), equalTo("my.message.key"));
        verify(appender).doAppend(any());
    }

    @Test
    void constraintViolationWorks() throws Exception {
        when(messages.get(IsInteger.KEY, context, Optional.of(result)))
                .thenReturn(Optional.of("This simulates the translated message!"));

        assertThat(translate(integerViolation()), equalTo("This simulates the translated message!"));
        verifyNothingIsLogged();
    }

    @Test
    void constraintViolationWorksWithDefault() throws Exception {
        when(messages.get(IsInteger.KEY, context, Optional.of(result))).thenReturn(Optional.empty());

        assertThat(translate(integerViolation()), equalTo("theField must be an integer"));
        verifyNothingIsLogged();
    }

    private String translate(TemplateModel... args) throws TemplateModelException {
        return ((SimpleScalar) i18nMethod.exec(List.of(args))).getAsString();
    }

    private static TemplateModel integerViolation() {
        return new StringModel(new ConstraintViolation(IsInteger.KEY, "theField", IsInteger.MESSAGE), new BeansWrapper());
    }

    private void verifyNothingIsLogged() {
        verify(appender, never()).doAppend(any());
    }
}
