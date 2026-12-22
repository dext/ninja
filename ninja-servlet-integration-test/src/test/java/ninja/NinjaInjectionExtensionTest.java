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

import com.google.inject.Inject;
import etc.GreetingService;
import java.net.ConnectException;
import java.net.Socket;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import ninja.utils.NinjaTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.platform.testkit.engine.EngineTestKit;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;

/**
 *
 * @author ra
 */
@ExtendWith(NinjaInjectionExtension.class)
class NinjaInjectionExtensionTest {
    @Inject
    GreetingService greetingService;

    @Test
    void injectsMembersOfTheTestInstance() {
        assertThat(greetingService.hello(), is("hi!!!!"));
    }

    @Nested
    class InANestedClass {
        @Inject
        GreetingService nestedGreetingService;

        // GreetingService is a singleton, so both instances were injected by the same server.
        @Test
        void injectsBothInstancesFromTheSameServer(NinjaTestServer server) {
            assertSame(greetingService, nestedGreetingService);
            assertSame(server.getInjector().getInstance(GreetingService.class), greetingService);
        }
    }

    @Test
    void worksTogetherWithRecycledNinjaServerTester() {
        EngineTestKit.engine("junit-jupiter")
                .selectors(selectClass(WithRecycledServer.class))
                .execute()
                .allEvents()
                .assertStatistics(stats -> stats.failed(0));

        assertThat(WithRecycledServer.SERVERS, hasSize(6));
        assertThat(Set.copyOf(WithRecycledServer.SERVERS), hasSize(1));
    }

    @Test
    void stopsItsServerAfterTheClass() {
        EngineTestKit.engine("junit-jupiter")
                .selectors(selectClass(RemembersServerUrl.class))
                .execute()
                .testEvents()
                .assertStatistics(stats -> stats.succeeded(1));

        URI serverUrl = URI.create(RemembersServerUrl.SERVER_URL.get());
        assertThrows(ConnectException.class, () -> new Socket(serverUrl.getHost(), serverUrl.getPort()).close());
    }

    @ExtendWith(NinjaInjectionExtension.class)
    static class WithRecycledServer extends RecycledNinjaServerTester {
        static final List<NinjaTestServer> SERVERS = new ArrayList<>();

        @Inject
        GreetingService greetingService;

        WithRecycledServer(NinjaTestServer server) {
            SERVERS.add(server);
        }

        @BeforeAll
        static void beforeAll(NinjaTestServer server) {
            SERVERS.add(server);
        }

        @Test
        void injectsMembersAndParameter(NinjaTestServer server) {
            assertSame(getNinjaTestServer(), server);
            assertSame(server.getInjector().getInstance(GreetingService.class), greetingService);
            SERVERS.add(server);
        }

        @Nested
        class InANestedClass {
            @Test
            void injectsParameter(NinjaTestServer server) {
                SERVERS.add(server);
            }
        }

        @AfterAll
        static void afterAll(NinjaTestServer server) {
            SERVERS.add(server);
        }
    }

    @ExtendWith(NinjaInjectionExtension.class)
    static class RemembersServerUrl {
        static final AtomicReference<String> SERVER_URL = new AtomicReference<>();

        @Test
        void remembersServerUrl(NinjaTestServer server) {
            SERVER_URL.set(server.getServerUrl());
        }
    }
}
