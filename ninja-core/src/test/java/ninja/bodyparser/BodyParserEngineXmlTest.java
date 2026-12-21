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
import com.fasterxml.jackson.dataformat.xml.XmlMapper;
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
 * Unit tests for the Xml body parser.
 *
 * @author Thibault Meyer
 */
@ExtendWith(MockitoExtension.class)
class BodyParserEngineXmlTest {
    private static final String ALL_FIELDS =
            "<firstName>John</firstName><lastName>Do</lastName><birthYear>1664</birthYear><lastSeen>2015-03-15 15:45:00</lastSeen>";

    private final BodyParserEngineXml engine = new BodyParserEngineXml(new XmlMapper());

    @Mock
    private Context context;

    @Test
    void readsAValidBody() throws IOException {
        SimpleTestForm form = parse("<form>" + ALL_FIELDS + "</form>");

        assertEquals("John", form.firstName);
        assertEquals("Do", form.lastName);
        assertEquals(1664, form.birthYear);
        assertEquals(Instant.parse("2015-03-15T15:45:00Z"), form.lastSeen.toInstant());
    }

    @Test
    void missingVariablesStayNull() throws IOException {
        SimpleTestForm form = parse("<form><firstName>John</firstName><lastName>Do</lastName></form>");

        assertEquals("John", form.firstName);
        assertEquals("Do", form.lastName);
        assertNull(form.birthYear);
        assertNull(form.lastSeen);
    }

    @ParameterizedTest
    @EmptySource
    @ValueSource(strings = {"<form>" + ALL_FIELDS + "</>", ALL_FIELDS})
    void invalidBodyIsABadRequest(String xml) {
        assertThrows(BadRequestException.class, () -> parse(xml));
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
