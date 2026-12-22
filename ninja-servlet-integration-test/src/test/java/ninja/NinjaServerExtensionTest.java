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

import com.google.inject.Injector;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.ConnectException;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse.BodyHandlers;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import ninja.utils.NinjaProperties;
import ninja.utils.NinjaTestServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance.Lifecycle;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.Parameter;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.junit.platform.testkit.engine.EngineTestKit;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.is;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.platform.engine.discovery.DiscoverySelectors.selectClass;

/**
 * Runs small test classes through the Jupiter engine. Each of them notes which server it saw at which moment
 * and what that server answered.
 */
class NinjaServerExtensionTest {
    private static final List<Observation> OBSERVATIONS = new ArrayList<>();

    @BeforeEach
    void forgetObservations() {
        OBSERVATIONS.clear();
    }

    @Test
    void oneServerAnswersFromBeforeAllToAfterAllIncludingNestedClasses() {
        run(WithNestedClasses.class);

        assertThat(moments(), contains(
                "beforeAll", "outer constructor", "outer beforeEach", "outer test",
                "outer constructor", "outer beforeEach", "nested test",
                "outer constructor", "outer beforeEach", "deeply nested test",
                "afterAll of the nested class",
                "afterAll"));
        assertThat(OBSERVATIONS.stream().map(Observation::status).toList(), everyItem(is(200)));
        assertThat(servers(), hasSize(1));
    }

    @Test
    void serverRefusesConnectionsOnceTheClassIsDone() {
        run(WithNestedClasses.class);

        assertRefusesConnections(OBSERVATIONS.getFirst().baseUrl());
    }

    @Test
    void consecutiveClassesGetDifferentServers() {
        run(FirstClass.class, SecondClass.class);

        assertThat(moments(), contains("first class", "second class"));
        assertThat(servers(), hasSize(2));
        assertThat(OBSERVATIONS.stream().map(Observation::status).toList(), everyItem(is(200)));
    }

    @Test
    void serverIsRunningWhenAPerClassInstanceIsCreated() {
        run(PerClassLifecycle.class);

        assertThat(moments(), contains("instance initializer", "beforeAll", "test"));
        assertThat(servers(), hasSize(1));
    }

    @Test
    void serverIsInjectedAsAParameterWithoutTheBaseClass() {
        run(ParametersOnly.class);

        assertThat(moments(), contains("constructor parameter", "method parameter"));
        assertThat(servers(), hasSize(1));
        assertRefusesConnections(OBSERVATIONS.getFirst().baseUrl());
    }

    @Test
    void serverStopsWhenATestFails() {
        EngineTestKit.engine("junit-jupiter")
                .selectors(selectClass(FailingClass.class))
                .execute()
                .testEvents()
                .assertStatistics(stats -> stats.started(1).failed(1));

        assertThat(OBSERVATIONS, hasSize(1));
        assertRefusesConnections(OBSERVATIONS.getFirst().baseUrl());
    }

    @Test
    void serverStopsWhenBeforeAllFails() {
        EngineTestKit.engine("junit-jupiter")
                .selectors(selectClass(FailingBeforeAll.class))
                .execute()
                .containerEvents()
                .assertStatistics(stats -> stats.failed(1));

        assertThat(moments(), contains("failing beforeAll"));
        assertRefusesConnections(OBSERVATIONS.getFirst().baseUrl());
    }

    @ParameterizedTest
    @ValueSource(classes = {FailingConstructor.class, FailingPerClassConstructor.class})
    void serverStopsWhenTheConstructorFails(Class<?> testClass) {
        EngineTestKit.engine("junit-jupiter")
                .selectors(selectClass(testClass))
                .execute()
                .allEvents()
                .assertStatistics(stats -> stats.failed(1));

        assertThat(moments(), contains("failing constructor"));
        assertRefusesConnections(OBSERVATIONS.getFirst().baseUrl());
    }

    @Test
    void parameterizedClassUsesOneServerForAllInvocationsAndNestedClasses() {
        run(ParameterizedWithNestedClass.class);

        assertThat(moments(), contains("test a", "nested test a", "test b", "nested test b"));
        assertThat(OBSERVATIONS.stream().map(Observation::status).toList(), everyItem(is(200)));
        assertThat(servers(), hasSize(1));
        assertRefusesConnections(OBSERVATIONS.getFirst().baseUrl());
    }

    private static void run(Class<?>... testClasses) {
        EngineTestKit.engine("junit-jupiter")
                .selectors(Stream.of(testClasses).map(testClass -> selectClass(testClass)).toList())
                .execute()
                .allEvents()
                .assertStatistics(stats -> stats.failed(0));
    }

    private static List<String> moments() {
        return OBSERVATIONS.stream().map(Observation::moment).toList();
    }

    private static List<NinjaTestServer> servers() {
        return OBSERVATIONS.stream().map(Observation::server).distinct().toList();
    }

    private static void observe(String moment, NinjaTestServer server) {
        OBSERVATIONS.add(new Observation(moment, server, server.getBaseUrl(), requestIndex(server.getBaseUrl())));
    }

    private static int requestIndex(String baseUrl) {
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/")).build();
            return client.send(request, BodyHandlers.discarding()).statusCode();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void assertRefusesConnections(String baseUrl) {
        URI uri = URI.create(baseUrl);
        assertThrows(ConnectException.class, () -> new Socket(uri.getHost(), uri.getPort()).close());
    }

    private record Observation(String moment, NinjaTestServer server, String baseUrl, int status) {
    }

    static class WithNestedClasses extends RecycledNinjaServerTester {
        private final Injector injector = getInjector();

        WithNestedClasses() {
            observe("outer constructor", getNinjaTestServer());
        }

        @BeforeAll
        static void beforeAll(NinjaTestServer server) {
            observe("beforeAll", server);
        }

        @BeforeEach
        void beforeEach() {
            observe("outer beforeEach", getNinjaTestServer());
        }

        @Test
        void usesInheritedMethods() {
            observe("outer test", getNinjaTestServer());

            assertSame(getNinjaTestServer().getInjector(), injector);
            assertThat(withBaseUrl("/path"), is(getNinjaTestServer().getBaseUrl() + "/path"));
            assertThat(injector.getInstance(NinjaProperties.class).isTest(), is(true));
        }

        @Nested
        class NestedClass {
            @Test
            void nestedTest(NinjaTestServer server) {
                observe("nested test", server);
                assertSame(getNinjaTestServer(), server);
            }

            @AfterAll
            static void afterAllOfNestedClass(NinjaTestServer server) {
                observe("afterAll of the nested class", server);
            }

            @Nested
            class DeeplyNestedClass {
                @Test
                void deeplyNestedTest() {
                    observe("deeply nested test", getNinjaTestServer());
                }
            }
        }

        @AfterAll
        static void afterAll(NinjaTestServer server) {
            observe("afterAll", server);
        }
    }

    static class FirstClass extends RecycledNinjaServerTester {
        @Test
        void test() {
            observe("first class", getNinjaTestServer());
        }
    }

    static class SecondClass extends RecycledNinjaServerTester {
        @Test
        void test() {
            observe("second class", getNinjaTestServer());
            assertNotSame(OBSERVATIONS.getFirst().server(), getNinjaTestServer());
        }
    }

    @TestInstance(Lifecycle.PER_CLASS)
    static class PerClassLifecycle extends RecycledNinjaServerTester {
        {
            observe("instance initializer", getNinjaTestServer());
        }

        @BeforeAll
        void beforeAll() {
            observe("beforeAll", getNinjaTestServer());
        }

        @Test
        void test() {
            observe("test", getNinjaTestServer());
        }
    }

    @ExtendWith(NinjaServerExtension.class)
    static class ParametersOnly {
        ParametersOnly(NinjaTestServer server) {
            observe("constructor parameter", server);
        }

        @Test
        void test(NinjaTestServer server) {
            observe("method parameter", server);
        }
    }

    static class FailingBeforeAll extends RecycledNinjaServerTester {
        @BeforeAll
        static void beforeAll(NinjaTestServer server) {
            observe("failing beforeAll", server);
            throw new IllegalStateException("expected");
        }

        @Test
        void neverRuns() {
            observe("test", getNinjaTestServer());
        }
    }

    static class FailingConstructor extends RecycledNinjaServerTester {
        FailingConstructor() {
            observe("failing constructor", getNinjaTestServer());
            throw new IllegalStateException("expected");
        }

        @Test
        void neverRuns() {
            observe("test", getNinjaTestServer());
        }
    }

    // Here the constructor fails before beforeAll is called.
    @TestInstance(Lifecycle.PER_CLASS)
    static class FailingPerClassConstructor extends FailingConstructor {
    }

    @ParameterizedClass
    @ValueSource(strings = {"a", "b"})
    static class ParameterizedWithNestedClass extends RecycledNinjaServerTester {
        @Parameter
        String value;

        @Test
        void test(NinjaTestServer server) {
            observe("test " + value, server);
        }

        @Nested
        class NestedClass {
            @Test
            void nestedTest(NinjaTestServer server) {
                observe("nested test " + value, server);
            }
        }
    }

    static class FailingClass extends RecycledNinjaServerTester {
        @Test
        void fails() {
            observe("failing test", getNinjaTestServer());
            throw new IllegalStateException("expected");
        }
    }
}
