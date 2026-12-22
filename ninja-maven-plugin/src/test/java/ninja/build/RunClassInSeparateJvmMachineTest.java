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
import org.zeroturnaround.exec.StartedProcess;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.util.List;

import static com.google.code.tempusfugit.temporal.Duration.millis;
import static com.google.code.tempusfugit.temporal.Timeout.timeout;
import static com.google.code.tempusfugit.temporal.WaitFor.waitOrTimeout;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RunClassInSeparateJvmMachineTest {
    private final RunClassInSeparateJvmMachine machine = new RunClassInSeparateJvmMachine(
            "FakeDaemon",
            FakeDaemonMain.class.getName(),
            List.of(System.getProperty("java.class.path").split(File.pathSeparator)),
            List.of(),
            new File("."));

    private final ByteArrayOutputStream output = captureOutput();

    @Test
    void startProcess() throws Exception {
        StartedProcess startedProcess = machine.startProcess();

        assertTrue(startedProcess.getProcess().isAlive());
        waitForTheDaemonToSayHello(output);

        startedProcess.getProcess().destroy();
        startedProcess.getFuture().get();
    }

    @Test
    void restart() throws Exception {
        StartedProcess first = restartMachine();
        assertTrue(first.getProcess().isAlive());
        waitForTheDaemonToSayHello(output);

        ByteArrayOutputStream secondOutput = captureOutput();
        StartedProcess second = restartMachine();

        assertNotEquals(first, second);
        assertTrue(second.getProcess().isAlive());
        assertFalse(first.getProcess().isAlive());
        waitForTheDaemonToSayHello(secondOutput);
    }

    @Test
    void onlyTheLastProcessSurvivesQuickRestarts() {
        StartedProcess first = restartMachine();
        StartedProcess second = restartMachine();
        StartedProcess third = restartMachine();
        StartedProcess fourth = restartMachine();

        assertNotEquals(first, second);
        assertTrue(fourth.getProcess().isAlive());
        assertFalse(first.getProcess().isAlive());
        assertFalse(second.getProcess().isAlive());
        assertFalse(third.getProcess().isAlive());
    }

    private StartedProcess restartMachine() {
        machine.restart();
        return machine.getActiveProcess();
    }

    private ByteArrayOutputStream captureOutput() {
        ByteArrayOutputStream captured = new ByteArrayOutputStream();
        machine.setOutput(captured);
        return captured;
    }

    private static void waitForTheDaemonToSayHello(ByteArrayOutputStream output) throws Exception {
        waitOrTimeout(() -> output.toString(UTF_8).trim().equals("Hello, i am a fake daemon"), timeout(millis(10000)));
    }
}
