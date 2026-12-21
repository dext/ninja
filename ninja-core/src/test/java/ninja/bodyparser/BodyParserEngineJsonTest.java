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

package ninja.bodyparser;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Calendar;
import ninja.Context;
import ninja.exceptions.BadRequestException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

/**
 * Unit tests for the Json body parser.
 *
 * @author Thibault Meyer
 */
@ExtendWith(MockitoExtension.class)
class BodyParserEngineJsonTest {
    private final BodyParserEngineJson engine = new BodyParserEngineJson(new ObjectMapper());

    @Mock
    private Context context;

    @ParameterizedTest
    @ValueSource(strings = {
            "{\"firstName\":\"John\", \"lastName\":\"Do\", \"birthYear\":1664, \"lastSeen\":\"2015-03-15 15:45:00\"}",
            "  \n\n\n    {  \n    \"firstName\"  \n  :   \"John\", \"lastName\"\n : \"Do\", \"birthYear\":1664,\n \"lastSeen\":\"2015-03-15 15:45:00\"}   "})
    void readsAValidBody(String json) throws IOException {
        SimpleTestForm form = parse(json);

        assertEquals("John", form.firstName);
        assertEquals("Do", form.lastName);
        assertEquals(1664, form.birthYear);
        assertEquals(Instant.parse("2015-03-15T15:45:00Z"), form.lastSeen.toInstant());
    }

    @Test
    void missingVariablesStayNull() throws IOException {
        SimpleTestForm form = parse("{\"firstName\":\"John\", \"lastName\":\"Do\"}");

        assertEquals("John", form.firstName);
        assertEquals("Do", form.lastName);
        assertNull(form.birthYear);
        assertNull(form.lastSeen);
    }

    @ParameterizedTest
    @EmptySource
    @ValueSource(strings = "{\"firstName\":\"John\", \"lastName\":\"Do\", \"birthYear\":1664, \"lastSeen\":\"2015-03-15 15:45:00\"")
    void invalidBodyIsABadRequest(String json) {
        assertThrows(BadRequestException.class, () -> parse(json));
    }

    private SimpleTestForm parse(String body) throws IOException {
        when(context.getInputStream()).thenReturn(new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8)));
        return engine.invoke(context, SimpleTestForm.class);
    }

    private static final class SimpleTestForm {
        public String firstName;
        public String lastName;
        public Integer birthYear;

        @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd hh:mm:ss", timezone = "GMT")
        public Calendar lastSeen;
    }
}
