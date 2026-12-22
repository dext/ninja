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

package ninja;

import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

class AssetsControllerHelperTest {
    private final AssetsControllerHelper assetsControllerHelper = new AssetsControllerHelper();

    @ParameterizedTest
    @CsvSource(textBlock = """
            /dir1/test.test,           dir1/test.test
            dir1/test.test,            dir1/test.test
            /dir1/../dir2/file.test,   dir2/file.test
            '',                        ''
            /../test.test,
            ../test.test,
            ,
            """)
    void normalizesPathAndRefusesToLeaveTheRoot(String path, String normalizedPath) {
        assertEquals(normalizedPath, assetsControllerHelper.normalizePathWithoutLeadingSlash(path, true));
    }

    @Test
    void jarUrlIsNotADirectory() throws Exception {
        assertThat(assetsControllerHelper.isDirectoryURL(new URL("jar:file:/home/ninja/ninja.jar!/")), is(false));
    }

    @ParameterizedTest
    @CsvSource({"/assets/testasset.txt, false", "/assets/assets/, true"})
    void recognizesDirectoriesOnTheClasspath(String resource, boolean isDirectory) {
        assertThat(assetsControllerHelper.isDirectoryURL(getClass().getResource(resource)), is(isDirectory));
    }

    @Test
    void recognizesDirectoryWithSpecialCharactersInItsName(@TempDir Path tempDir) throws Exception {
        Path directory = Files.createDirectory(tempDir.resolve("a#b"));
        assertThat(assetsControllerHelper.isDirectoryURL(directory.toUri().toURL()), is(true));
    }
}
