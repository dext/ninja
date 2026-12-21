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

import freemarker.template.Configuration;
import java.io.StringWriter;
import java.io.Writer;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import javax.inject.Singleton;
import ninja.Context;
import ninja.Result;
import ninja.Results;
import ninja.Route;
import ninja.exceptions.RenderingException;
import ninja.i18n.Lang;
import ninja.i18n.Messages;
import ninja.session.FlashScope;
import ninja.session.Session;
import ninja.utils.NinjaProperties;
import ninja.utils.ResponseStreams;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.slf4j.Logger;

import static ninja.template.TemplateEngineFreemarker.FREEMARKER_CONFIGURATION_FILE_SUFFIX;
import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.CoreMatchers.notNullValue;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TemplateEngineFreemarkerTest {
    @Mock
    private Lang lang;

    @Mock
    private Logger logger;

    @Mock
    private TemplateEngineHelper templateEngineHelper;

    @Mock
    private TemplateEngineManager templateEngineManager;

    @Mock
    private TemplateEngineFreemarkerReverseRouteMethod templateEngineFreemarkerReverseRouteMethod;

    @Mock
    private TemplateEngineFreemarkerAssetsAtMethod templateEngineFreemarkerAssetsAtMethod;

    @Mock
    private TemplateEngineFreemarkerWebJarsAtMethod templateEngineFreemarkerWebJarsAtMethod;

    @Mock
    private NinjaProperties ninjaProperties;

    @Mock
    private Messages messages;

    @Mock
    private Context context;

    @Mock
    private Result result;

    @Mock
    private Route route;

    private TemplateEngineFreemarker templateEngineFreemarker;

    private Writer writer;

    @BeforeEach
    void before() throws Exception {
        //Setup that allows to to execute invoke(...) in a very minimal version.
        when(ninjaProperties.getWithDefault(FREEMARKER_CONFIGURATION_FILE_SUFFIX, ".ftl.html")).thenReturn(".ftl.html");

        templateEngineFreemarker
                = new TemplateEngineFreemarker(
                        messages,
                        lang,
                        logger,
                        templateEngineHelper,
                        templateEngineManager,
                        templateEngineFreemarkerReverseRouteMethod,
                        templateEngineFreemarkerAssetsAtMethod,
                        templateEngineFreemarkerWebJarsAtMethod,
                        ninjaProperties);

        lenient().when(lang.getLanguage(any(Context.class), any(Optional.class))).thenReturn(Optional.empty());

        Session session = mock(Session.class);
        lenient().when(session.isEmpty()).thenReturn(true);
        lenient().when(context.getSession()).thenReturn(session);
        lenient().when(context.getRoute()).thenReturn(route);
        lenient().when(lang.getLocaleFromStringOrDefault(any(Optional.class))).thenReturn(Locale.ENGLISH);

        FlashScope flashScope = mock(FlashScope.class);
        Map<String, String> flashScopeData = new HashMap<>();
        lenient().when(flashScope.getCurrentFlashCookieData()).thenReturn(flashScopeData);
        lenient().when(context.getFlashScope()).thenReturn(flashScope);

        lenient().when(templateEngineHelper.getTemplateForResult(any(Route.class), any(Result.class), anyString())).thenReturn("views/template.ftl.html");

        writer = new StringWriter();
        ResponseStreams responseStreams = mock(ResponseStreams.class);
        lenient().when(context.finalizeHeaders(any(Result.class))).thenReturn(responseStreams);
        lenient().when(responseStreams.getWriter()).thenReturn(writer);
    }

    @Test
    void templateEngineFreemarkerHasSingletonAnnotation() {
        Singleton singleton = TemplateEngineFreemarker.class.getAnnotation(Singleton.class);
        assertThat(singleton, notNullValue());
    }

    @Test
    void basicInvocation() {
        templateEngineFreemarker.invoke(context, Results.ok());
        verify(ninjaProperties).getWithDefault(TemplateEngineFreemarker.FREEMARKER_CONFIGURATION_FILE_SUFFIX, ".ftl.html");
        assertThat(templateEngineFreemarker.getSuffixOfTemplatingEngine(), equalTo(".ftl.html"));
        verify(templateEngineHelper).getTemplateForResult(eq(route), any(Result.class), eq(".ftl.html"));
        assertThat(writer.toString(), equalTo("Just a plain template for testing..."));
    }

    @Test
    void configurationCanBeRetrieved() {
        templateEngineFreemarker.invoke(context, Results.ok());
        assertThat(templateEngineFreemarker.getConfiguration(), notNullValue(Configuration.class));
    }

    @Test
    void whenNotProdModeThrowsRenderingException() {
        when(templateEngineHelper.getTemplateForResult(any(Route.class), any(Result.class), anyString())).thenReturn("views/broken.ftl.html");
        // only freemarker templates generated exceptions to browser -- it makes
        // sense that this continues in diagnostic mode only
        //when(ninjaProperties.isDev()).thenReturn(true);
        //when(ninjaProperties.areDiagnosticsEnabled()).thenReturn(true);

        assertThrows(RenderingException.class, () -> templateEngineFreemarker.invoke(context, Results.ok()));
    }

    @Test
    void prodModeThrowsTemplateException() throws RuntimeException {
        when(templateEngineHelper.getTemplateForResult(any(Route.class), any(Result.class), anyString())).thenReturn("views/broken.ftl.html");
        assertThrows(RuntimeException.class, () -> templateEngineFreemarker.invoke(context, Results.ok()));
    }
}
