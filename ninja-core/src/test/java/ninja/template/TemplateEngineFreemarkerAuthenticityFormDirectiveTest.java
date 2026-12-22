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

import freemarker.core.Environment;
import freemarker.template.Configuration;
import freemarker.template.Template;
import freemarker.template.TemplateException;
import freemarker.template.TemplateModel;
import freemarker.template.Version;
import ninja.Context;
import ninja.session.Session;
import ninja.template.directives.TemplateEngineFreemarkerAuthenticityFormDirective;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.StringWriter;
import java.util.Map;

import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TemplateEngineFreemarkerAuthenticityFormDirectiveTest {
    @Mock
    private Context context;

    @Mock
    private Session session;

    @InjectMocks
    private TemplateEngineFreemarkerAuthenticityFormDirective directive;

    @Test
    void authenticityTokenIsNotCalledInConstructor() {
        verify(session, never()).getAuthenticityToken();
    }

    @Test
    void writesTheAuthenticityToken() throws Exception {
        when(context.getSession()).thenReturn(session);
        when(session.getAuthenticityToken()).thenReturn("12345");
        Template template = mock(Template.class);
        Configuration configuration = mock(Configuration.class);
        when(template.getConfiguration()).thenReturn(configuration);
        when(configuration.getIncompatibleImprovements()).thenReturn(new Version(2, 3, 28));
        StringWriter writer = new StringWriter();

        directive.execute(new Environment(template, null, writer), Map.of(), new TemplateModel[0], null);

        assertThat(writer.toString(), equalTo("<input type=\"hidden\" value=\"12345\" name=\"authenticityToken\" />"));
        verify(session).getAuthenticityToken();
    }

    @Test
    void parametersAreRejected() {
        assertThrows(TemplateException.class, () -> directive.execute(null, Map.of("foo", "bar"), null, null));
    }

    @Test
    void loopVariablesAreRejected() {
        TemplateModel[] loopVars = {new TemplateModel() {}};

        assertThrows(TemplateException.class, () -> directive.execute(null, Map.of(), loopVars, null));
    }
}
