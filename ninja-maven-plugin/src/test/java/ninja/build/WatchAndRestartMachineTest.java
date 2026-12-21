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

package ninja.build;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;

import static ninja.maven.NinjaMavenPluginConstants.DEFAULT_EXCLUDE_PATTERNS;
import static org.hamcrest.CoreMatchers.is;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class WatchAndRestartMachineTest {
    @Test
    void restartsWhenAFileThatIsNotExcludedChanges(@TempDir Path watchDir) throws Exception {
        Path assetsDir = Files.createDirectory(watchDir.resolve("assets"));
        Path txtFile = watchDir.resolve("test.txt");
        Path excludedFile = assetsDir.resolve("test.png");
        Path includedFile = assetsDir.resolve("included.txt");
        DelayedRestartTrigger restartTrigger = mock(DelayedRestartTrigger.class);
        WatchAndRestartMachine watcher = new WatchAndRestartMachine(
                watchDir, Set.of("(.*)included.txt"), Set.of(DEFAULT_EXCLUDE_PATTERNS), restartTrigger);
        Thread watcherThread = new Thread(watcher);
        watcherThread.start();

        try {
            Files.createFile(txtFile);
            verify(restartTrigger, timeout(10000)).trigger();
            reset(restartTrigger);

            Files.writeString(txtFile, "Hello!");
            assertRestartTriggered(restartTrigger);
            reset(restartTrigger);

            Files.createFile(excludedFile);
            verify(restartTrigger, after(500).never()).trigger();

            Files.writeString(excludedFile, "Hello!");
            verify(restartTrigger, after(500).never()).trigger();

            Files.createFile(includedFile);
            assertRestartTriggered(restartTrigger);
        } finally {
            watcher.shutdown();
            watcherThread.interrupt();
        }
    }

    // Windows may report one change as two.
    private static void assertRestartTriggered(DelayedRestartTrigger restartTrigger) {
        verify(restartTrigger, timeout(10000).atLeast(1)).trigger();
        verify(restartTrigger, atMost(2)).trigger();
    }

    @ParameterizedTest
    @CsvSource({
            "target/classes/assets/js/script.js, true",
            "/assets/, true",
            "target/classes/completelyDifferentPath, false",
            "target/classes/views/ApplicationController/index.ftl.html, true",
            "target/classes/views/ApplicationController/index.ftl.html.bam, false"
    })
    void excludesAssetsAndTemplatesByDefault(String path, boolean excluded) {
        assertEquals(excluded, WatchAndRestartMachine.checkIfWouldBeExcluded(
                Set.of(DEFAULT_EXCLUDE_PATTERNS), path.replace("/", File.separator)));
    }
}
