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

package ninja.metrics.graphite;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
//import org.powermock.api.mockito.PowerMockito;
//import org.powermock.core.classloader.annotations.PrepareForTest;
//import org.powermock.modules.junit4.PowerMockRunner;

import com.codahale.metrics.graphite.GraphiteReporter;
import com.codahale.metrics.graphite.GraphiteReporter.Builder;
import com.codahale.metrics.graphite.GraphiteSender;

import ninja.metrics.MetricsService;
import ninja.utils.NinjaPropertiesImpl;

@Disabled("PowerMock is old and unsupported")
//@PrepareForTest(GraphiteReporter.class)
//@RunWith(PowerMockRunner.class)
@ExtendWith(MockitoExtension.class)
class NinjaGraphiteTest {
    private static final String TEST_HOSTNAME = "test.hostname";
    private static final String TEST_PREFIX = "my.prefix";

    @Mock
    private NinjaPropertiesImpl ninjaProperties;

    @Mock
    private MetricsService metricsService;

    @Mock
    private Builder builder;

    private NinjaGraphite ninjaGraphite;

    @BeforeEach
    void setup() {
        when(metricsService.getHostname()).thenReturn(TEST_HOSTNAME);
        when(ninjaProperties.getBooleanWithDefault(eq("metrics.graphite.enabled"), anyBoolean())).thenReturn(Boolean.TRUE);
        when(ninjaProperties.getOrDie(eq("metrics.graphite.address"))).thenReturn("localhost");
        when(ninjaProperties.getIntegerWithDefault(eq("metrics.graphite.port"), anyInt())).thenReturn(2003);
        when(ninjaProperties.getBooleanWithDefault(eq("metrics.graphite.pickled"), anyBoolean())).thenReturn(Boolean.FALSE);
        when(ninjaProperties.getWithDefault(eq("metrics.graphite.period"), anyString())).thenReturn("60s");

//        PowerMockito.mockStatic(GraphiteReporter.class);
//        PowerMockito.when(GraphiteReporter.forRegistry(any())).thenReturn(builder);
        when(builder.prefixedWith(anyString())).thenCallRealMethod();
        when(builder.convertRatesTo(any())).thenCallRealMethod();
        when(builder.convertDurationsTo(any())).thenCallRealMethod();
        when(builder.filter(any())).thenCallRealMethod();
        when(builder.build(any(GraphiteSender.class))).thenCallRealMethod();

        // create instance under test
        ninjaGraphite = new NinjaGraphite(ninjaProperties, metricsService);
    }

    @ParameterizedTest
    @NullAndEmptySource
    void hostnameIsTheDefaultPrefix(String prefix) {
        when(ninjaProperties.get(eq("metrics.graphite.prefix"))).thenReturn(prefix);
        ninjaGraphite.start();
        verify(builder).prefixedWith(TEST_HOSTNAME);
    }

    @Test
    void withCustomPrefix() {
        when(ninjaProperties.get(eq("metrics.graphite.prefix"))).thenReturn(TEST_PREFIX);
        ninjaGraphite.start();
        verify(builder).prefixedWith(TEST_PREFIX);
    }

    @AfterEach
    void teardown() {
        if (ninjaGraphite != null) {
            ninjaGraphite.stop();
        }
    }
}
