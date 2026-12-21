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

package ninja.diagnostics;

import com.google.common.collect.ImmutableMap;
import ninja.Context;
import ninja.NinjaDefault;
import ninja.Result;
import ninja.Results;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.CoreMatchers.instanceOf;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

/**
 *
 * @author joelauer
 */
@ExtendWith(MockitoExtension.class)
class DiagnosticErrorRendererTest {
    @Mock
    private Context context;

    @Test
    void rendersA401() throws Exception {
        when(context.getMethod()).thenReturn("GET");
        when(context.getContextPath()).thenReturn("/");

        Result testResult = Results.unauthorized();

        DiagnosticError de = DiagnosticErrorBuilder.build401UnauthorizedDiagnosticError();

        assertEquals(-1, de.getLineNumberOfError());
        assertEquals(-1, de.getLineNumberOfSourceLines());
        assertNull(de.getThrowable());

        DiagnosticErrorRenderer renderer = DiagnosticErrorRenderer.build(context, testResult, de);

        String out = renderer.render();

        assertTrue(out.contains("Diagnostic Error"));
        assertTrue(out.contains("401"));
    }

    @Test
    void escapesHtml() throws Exception {
        NinjaDefault ninja = spy(new NinjaDefault());

        doReturn(Boolean.TRUE).when(ninja).isDiagnosticsEnabled();

        // build context that will have HTML entites in key spots

        when(context.getMethod()).thenReturn("GET");
        when(context.getContextPath()).thenReturn("/");
        when(context.getAttributes()).thenReturn(ImmutableMap.of("TEST-ATTR", (Object) "Attribute with < > & entities"));

        Result testResult = ninja.getInternalServerErrorResult(context, new Exception("Exception message with < > & entities"), null);

        // renderable in testResult is the DiagnosticError

        assertNotNull(testResult);
        assertNotNull(testResult.getRenderable());
        assertThat(testResult.getRenderable(), instanceOf(DiagnosticError.class));

        DiagnosticError de = (DiagnosticError) testResult.getRenderable();

        DiagnosticErrorRenderer renderer = DiagnosticErrorRenderer.build(context, testResult, de);

        String out = renderer.render();

        assertThat(out, containsString("Attribute with &lt; &gt; &amp; entities"));
        assertThat(out, containsString("Exception message with &lt; &gt; &amp; entities"));
    }
}
