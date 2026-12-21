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

import com.fasterxml.jackson.databind.ObjectMapper;
import ninja.Context;
import ninja.Result;
import ninja.Results;
import ninja.utils.NinjaProperties;
import ninja.utils.ResponseStreams;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.List;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests for JSONP render.
 */
@ExtendWith(MockitoExtension.class)
class TemplateEngineJsonPTest {
    @Mock
    NinjaProperties properties;

    @Mock
    Context context;

    @Mock
    ResponseStreams responseStreams;

    @ParameterizedTest(name = "callback parameter {0}")
    @CsvSource(textBlock = """
            App.callback, App.callback([123])
            # missing or not secure
            ,             onResponse([123])
            .callback,    onResponse([123])
            """)
    void wrapsTheJsonInTheCallback(String callback, String expected) throws IOException {
        Result result = Results.jsonp().render(List.of(123));
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        when(properties.getWithDefault("ninja.jsonp.callbackParameter", TemplateEngineJsonP.DEFAULT_CALLBACK_PARAMETER_NAME))
                .thenReturn("callback");
        when(context.getParameter("callback", TemplateEngineJsonP.DEFAULT_CALLBACK_PARAMETER_VALUE)).thenReturn(callback);
        when(context.finalizeHeaders(result)).thenReturn(responseStreams);
        when(responseStreams.getOutputStream()).thenReturn(outputStream);

        new TemplateEngineJsonP(new ObjectMapper(), properties).invoke(context, result);

        assertEquals(expected, outputStream.toString(UTF_8));
        verify(context).finalizeHeaders(result);
    }

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource(textBlock = """
            simple function,                   onResponse
            object function,                   MyPath.path
            longer object function,            MyApp.Path.myCallback123
            path with numbers,                 MyApp123.Path789.myCallback123
            complex path,                      Ext.data.JsonP.callback4
            $ in identity,                     $42.ajaxHandler
            """)
    void acceptsASecureCallbackName(String description, String callback) {
        assertTrue(TemplateEngineJsonP.isThisASecureCallbackName(callback));
    }

    @ParameterizedTest(name = "{0}: {1}")
    @CsvSource(textBlock = """
            wrong first character,             42$.q
            period in the front,               .onResponse
            period in the end,                 onResponse.
            period in the front of a path,     .MyPath.path
            period in the end of a path,       MyPath.path.path2.
            two subsequent periods,            MyPath..path.path2
            function call,                     alert(document.cookie)
            # valid JavaScript that the validator does not support
            simple array,                      somearray[12345]
            unicode escape of a letter,        \\u0062oo
            unicode escape of a space,         \\u0020
            """)
    void rejectsAnyOtherCallbackName(String description, String callback) {
        assertFalse(TemplateEngineJsonP.isThisASecureCallbackName(callback));
    }
}
