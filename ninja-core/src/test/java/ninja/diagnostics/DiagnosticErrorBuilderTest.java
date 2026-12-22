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

import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

class DiagnosticErrorBuilderTest {
    private final String originalBaseDirectory = DiagnosticErrorBuilder.baseDirectory;

    @AfterEach
    void restoreBaseDirectory() {
        DiagnosticErrorBuilder.baseDirectory = originalBaseDirectory;
    }

    @Test
    void stackTraceAnalysis() {
        Exception e = new Exception("me!");

        // this class is not below the default directory of the project's sources
        assertNull(DiagnosticErrorBuilder.findFirstStackTraceElementWithSourceCodeInProject(e));

        DiagnosticErrorBuilder.baseDirectory = Path.of("src", "test", "java").toString();
        StackTraceElement element = DiagnosticErrorBuilder.findFirstStackTraceElementWithSourceCodeInProject(e);

        assertSame(e.getStackTrace()[0], element);
        assertEquals(Path.of("ninja", "diagnostics", "DiagnosticErrorBuilderTest.java").toString(),
                DiagnosticErrorBuilder.getSourceCodeRelativePathForStackTraceElement(element));
    }
}
