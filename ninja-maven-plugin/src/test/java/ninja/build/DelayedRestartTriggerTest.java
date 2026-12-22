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

import com.google.code.tempusfugit.temporal.Condition;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static com.google.code.tempusfugit.temporal.Conditions.isWaiting;
import static com.google.code.tempusfugit.temporal.Duration.millis;
import static com.google.code.tempusfugit.temporal.Timeout.timeout;
import static com.google.code.tempusfugit.temporal.WaitFor.waitOrTimeout;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;

class DelayedRestartTriggerTest {
    private final DelayedRestartTrigger restartTrigger =
            new DelayedRestartTrigger(mock(RunClassInSeparateJvmMachine.class));

    @AfterEach
    void shutdown() {
        restartTrigger.shutdown();
    }

    @Test
    void trigger() throws Exception {
        restartTrigger.setSettleDownMillis(10);
        startAndWaitUntilIdle();

        restartTrigger.trigger();

        waitFor(() -> restartTrigger.getRestartCount() > 0);
        waitFor(isWaiting(restartTrigger));
        assertEquals(0, restartTrigger.getAccumulatedTriggerCount());
    }

    @Test
    void triggersInAQuickRowCauseOneRestart() throws Exception {
        restartTrigger.setSettleDownMillis(1000L);
        startAndWaitUntilIdle();

        for (int i = 0; i < 4; i++) {
            restartTrigger.trigger();
            Thread.sleep(5);
        }

        waitFor(() -> restartTrigger.getRestartCount() > 0);
        waitFor(() -> {
            restartTrigger.interrupt();
            return restartTrigger.getAccumulatedTriggerCount() <= 0;
        });
        waitFor(isWaiting(restartTrigger));
        assertEquals(1, restartTrigger.getRestartCount());
        assertEquals(0, restartTrigger.getAccumulatedTriggerCount());
    }

    private void startAndWaitUntilIdle() throws Exception {
        restartTrigger.start();
        assertEquals(0, restartTrigger.getRestartCount());
        assertEquals(0, restartTrigger.getAccumulatedTriggerCount());
        waitFor(isWaiting(restartTrigger));
    }

    private static void waitFor(Condition condition) throws Exception {
        waitOrTimeout(condition, timeout(millis(10000)));
    }
}
