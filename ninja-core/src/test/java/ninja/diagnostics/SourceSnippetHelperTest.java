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

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 *
 * @author joelauer
 */
class SourceSnippetHelperTest {
    private static final Path BASE_DIR = Path.of("src", "test", "java");
    private static final Path SOURCE = Path.of("ninja", "diagnostics", "TestSource.txt");
    private static final Path UTF8_SOURCE = Path.of("ninja", "diagnostics", "TestSourceUTF8.txt");

    @ParameterizedTest(name = "{0} to {1}")
    @CsvSource({"1, 10", "-1, 1", "-10, -2"})
    void readsTheWholeFileWhenTheRangeDoesNotFit(int from, int to) throws IOException {
        SourceSnippet snippet = SourceSnippetHelper.readFromRelativeFilePath(BASE_DIR.toFile(), SOURCE.toString(), from, to);

        assertEquals(BASE_DIR.resolve(SOURCE).toUri(), snippet.getSourceLocation());
        assertEquals(List.of("first line", "second line", "third line"), snippet.getLines());
        assertEquals(1, snippet.getLineNumberFrom());
        assertEquals(3, snippet.getLineNumberTo());
    }

    @Test
    void readsTheAskedLines() throws IOException {
        SourceSnippet snippet = SourceSnippetHelper.readFromRelativeFilePath(BASE_DIR.toFile(), SOURCE.toString(), 1, 1);

        assertEquals(BASE_DIR.resolve(SOURCE).toUri(), snippet.getSourceLocation());
        assertEquals(List.of("first line"), snippet.getLines());
        assertEquals(1, snippet.getLineNumberFrom());
        assertEquals(1, snippet.getLineNumberTo());
    }

    @Test
    void readsUtf8() throws IOException {
        SourceSnippet snippet = SourceSnippetHelper.readFromRelativeFilePath(BASE_DIR.toFile(), UTF8_SOURCE.toString(), 1, 1);

        assertEquals("utf8=✓", snippet.getLines().get(0));
    }
}
