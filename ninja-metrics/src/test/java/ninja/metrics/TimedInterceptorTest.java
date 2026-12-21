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

package ninja.metrics;

import com.codahale.metrics.MetricRegistry;
import com.codahale.metrics.Timer.Context;
import com.codahale.metrics.Timer;
import com.google.inject.Provider;
import org.aopalliance.intercept.MethodInvocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TimedInterceptorTest {
    private static class TestObject {
        @Timed("timed_test")
        public void timedMethod() {
        }
    }

    @Mock
    private Provider<MetricsService> metricsServiceProvider;

    @Mock
    private MethodInvocation invocation;

    @Mock
    private MetricsService metricsService;

    @Mock
    private MetricRegistry metricsRegistry;

    @Mock
    private Timer timer;

    @Mock
    private Context timerContext;

    @Test
    void stopCalledNotClosed() throws Throwable {
        when(invocation.getMethod()).thenReturn(TestObject.class.getDeclaredMethod("timedMethod"));
        when(metricsServiceProvider.get()).thenReturn(metricsService);
        when(metricsService.getMetricRegistry()).thenReturn(metricsRegistry);
        when(metricsRegistry.timer(anyString())).thenReturn(timer);
        when(timer.time()).thenReturn(timerContext);

        new TimedInterceptor(metricsServiceProvider).invoke(invocation);

        verify(timerContext).stop();
        verify(timerContext, never()).close();
    }
}
