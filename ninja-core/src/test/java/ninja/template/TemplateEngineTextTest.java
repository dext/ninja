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

import ninja.Context;
import ninja.Result;
import ninja.utils.ResponseStreams;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.IOException;
import java.io.StringWriter;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests for text/plain render.
 */
@ExtendWith(MockitoExtension.class)
class TemplateEngineTextTest {
    @Mock
    private Context context;

    @Mock
    private ResponseStreams responseStreams;

    @Mock
    private Result result;

    @Test
    void rendersTheToStringOfTheObject() throws IOException {
        StringWriter writer = new StringWriter();
        when(result.getRenderable()).thenReturn(new TreeMap<>(Map.of("apples", "oranges", "cars", "trucks")));
        when(context.finalizeHeaders(result)).thenReturn(responseStreams);
        when(responseStreams.getWriter()).thenReturn(writer);

        new TemplateEngineText().invoke(context, result);

        assertEquals("{apples=oranges, cars=trucks}", writer.toString());
        verify(context).finalizeHeaders(result);
    }
}
