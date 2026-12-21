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
import com.google.inject.Provider;
import java.util.Collections;
import ninja.ControllerMethods.ControllerMethod0;
import ninja.ControllerMethods.ControllerMethod1;
import ninja.params.Param;
import ninja.params.ParamParsers;
import ninja.utils.MethodReference;
import ninja.utils.NinjaBaseDirectoryResolver;
import ninja.utils.NinjaProperties;
import ninja.validation.ValidationImpl;
import ninja.websockets.WebSockets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.anEmptyMap;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * => Most tests are done via class RoutesTest in project
 * ninja-servlet-integration-test.
 */
@ExtendWith(MockitoExtension.class)
class RouterImplTest {
    private Router router;

    @Mock
    private NinjaProperties ninjaProperties;

    private NinjaBaseDirectoryResolver ninjaBaseDirectoryResolver;

    @Mock
    private Injector injector;

    @Mock
    private Provider<TestController> testControllerProvider;

    @Mock
    private WebSockets webSockets;

    @Captor
    private ArgumentCaptor<Route> webSocketsCompileRouteCaptor;

    @BeforeEach
    @SuppressWarnings("Convert2Lambda")
    void before() {
        ninjaBaseDirectoryResolver = new NinjaBaseDirectoryResolver(ninjaProperties);
        when(webSockets.isEnabled()).thenReturn(true);
        lenient().when(testControllerProvider.get()).thenReturn(new TestController());
        when(injector.getProvider(TestController.class)).thenReturn(testControllerProvider);
        when(injector.getInstance(ParamParsers.class)).thenReturn(new ParamParsers(Collections.emptySet()));
        Provider<RouteBuilderImpl> routeBuilderImplProvider = mock(Provider.class);
        when(routeBuilderImplProvider.get()).thenAnswer(
                (invocation) -> new RouteBuilderImpl(ninjaProperties, ninjaBaseDirectoryResolver));
        router = new RouterImpl(injector, ninjaProperties, webSockets, routeBuilderImplProvider);

        // add route:
        router.GET().route("/testroute").with(TestController.class, "index");
        router.GET().route("/user/{email}/{id: .*}").with(TestController.class, "user");
        router.GET().route("/u{userId: .*}/entries/{entryId: .*}").with(TestController.class, "entry");

        // second route to index should not break reverse routing matching the first
        router.GET().route("/testroute/another_url_by_index").with(TestController.class, "index");
        router.GET().route("/ref").with(new MethodReference(TestController.class, "ref"));

        // functional interface / lambda routing
        TestController testController1 = new TestController("Hi!");
        router.GET().route("/any_instance_method_ref").with(TestController::home);
        router.GET().route("/any_instance_method_ref_exception").with(TestController::exception);
        router.GET().route("/any_instance_method_ref2").with(ControllerMethods.of(TestController::home));
        router.GET().route("/specific_instance_method_ref").with(testController1::message);
        router.GET().route("/specific_instance_method_ref_annotations").with(testController1::status);
        router.GET().route("/anonymous_method_ref").with(() -> Results.status(202));
        Result staticResult = Results.status(208);
        router.GET().route("/anonymous_method_ref_captured").with(() -> staticResult);
        router.GET().route("/anonymous_method_ref_context").with((Context context) -> Results.status(context.getParameterAsInteger("status")));
        router.GET().route("/anonymous_class").with(new ControllerMethod0() {
            @Override
            public Result apply() {
                return Results.status(203);
            }
        });
        router.GET().route("/anonymous_class_annotations").with(new ControllerMethod1<Integer>() {
            @Override
            public Result apply(@Param("status") Integer status) {
                return Results.status(status);
            }
        });
        router.WS().route("/websocket").with(TestController::websocket);

        router.compileRoutes();
    }

    @Test
    void webSocketRouteIsCompiledByWebSockets() {
        verify(webSockets).compileRoute(webSocketsCompileRouteCaptor.capture());

        Route route = webSocketsCompileRouteCaptor.getValue();

        assertThat(route.getHttpMethod(), is(Route.HTTP_METHOD_WEBSOCKET));
        assertThat(route.getUri(), is("/websocket"));
    }

    @Test
    void routeWithoutPathParamsHasNoPathParameters() {
        Route route = router.getRouteFor("GET", "/testroute");

        assertThat(route.getPathParametersEncoded("/testroute"), is(anEmptyMap()));
    }

    @Nested
    class ReverseRoute {
        @ParameterizedTest
        @ValueSource(strings = {"", "/myappcontext"})
        void startsWithTheContextPath(String contextPath) {
            when(ninjaProperties.getContextPath()).thenReturn(contextPath);

            assertThat(router.getReverseRoute(TestController.class, "index"), is(contextPath + "/testroute"));
        }

        @Test
        void fillsInPathParams() {
            when(ninjaProperties.getContextPath()).thenReturn("");

            String route = router.getReverseRoute(TestController.class, "user", "email", "me@me.com", "id", 10000);

            assertThat(route, is("/user/me@me.com/10000"));
        }

        @Test
        void addsUnknownParamsToTheQuery() {
            when(ninjaProperties.getContextPath()).thenReturn("");

            String route = router.getReverseRoute(
                    TestController.class, "user", "email", "me@me.com", "id", 10000, "q", "froglegs");

            assertThat(route, is("/user/me@me.com/10000?q=froglegs"));
        }

        @Test
        void fillsInPathParamsWithRegexNextToText() {
            when(ninjaProperties.getContextPath()).thenReturn("");

            String route = router.getReverseRoute(TestController.class, "entry", "userId", 1, "entryId", 100);

            assertThat(route, is("/u1/entries/100"));
        }

        @Test
        void findsARouteToAMethodReference() {
            when(ninjaProperties.getContextPath()).thenReturn("");

            assertThat(router.getReverseRoute(TestController.class, "ref"), is("/ref"));
            assertThat(router.getReverseRoute(new MethodReference(TestController.class, "ref")), is("/ref"));
        }
    }

    @ParameterizedTest
    @CsvSource({
            "/any_instance_method_ref, 201",
            "/any_instance_method_ref2, 201",
            "/anonymous_method_ref, 202",
            "/anonymous_class, 203"})
    void runsControllerMethodWithoutArguments(String path, int statusCode) {
        Result result = router.getRouteFor("GET", path).getFilterChain().next(null);

        assertThat(result.getStatusCode(), is(statusCode));
    }

    @Test
    void runsAnonymousMethodReferenceThatCapturesItsResult() {
        Context context = mock(Context.class);

        Result result = router.getRouteFor("GET", "/anonymous_method_ref_captured").getFilterChain().next(context);

        assertThat(result.getStatusCode(), is(208));
    }

    @Test
    void exceptionOfTheControllerMethodIsTheCause() {
        FilterChain filterChain = router.getRouteFor("GET", "/any_instance_method_ref_exception").getFilterChain();

        Exception e = assertThrows(Exception.class, () -> filterChain.next(null));

        assertThat(e.getCause().getMessage(), is("test"));
    }

    @Test
    void runsMethodOfASpecificControllerInstance() {
        Result result = router.getRouteFor("GET", "/specific_instance_method_ref").getFilterChain().next(null);

        assertThat(result.getRenderable(), is("Hi!"));
    }

    @Test
    void readsAnnotatedParametersOfASpecificControllerInstance() {
        Result result = runWithStatusParameter("/specific_instance_method_ref_annotations", "207");

        assertThat(result.getStatusCode(), is(207));
        assertThat(result.getRenderable(), is("Hi!"));
    }

    private Result runWithStatusParameter(String path, String status) {
        Context context = mock(Context.class);
        when(context.getParameter("status")).thenReturn(status);
        when(context.getValidation()).thenReturn(new ValidationImpl());

        return router.getRouteFor("GET", path).getFilterChain().next(context);
    }

    @Test
    void passesTheContextToAnAnonymousMethodReference() {
        Context context = mock(Context.class);
        when(context.getParameterAsInteger("status")).thenReturn(206);

        Result result = router.getRouteFor("GET", "/anonymous_method_ref_context").getFilterChain().next(context);

        assertThat(result.getStatusCode(), is(206));
    }

    @Test
    void readsAnnotatedParametersOfAnAnonymousClass() {
        Result result = runWithStatusParameter("/anonymous_class_annotations", "205");

        assertThat(result.getStatusCode(), is(205));
    }

    /**
     * A dummy TestController for mocking.
     */
    public static class TestController {
        private final String message;

        public TestController() {
            this("not set");
        }

        public TestController(String message) {
            this.message = message;
        }

        public Result index() {
            return Results.ok();
        }

        public Result user() {
            return Results.ok();
        }

        public Result entry() {
            return Results.ok();
        }

        public Result ref() {
            return Results.ok();
        }

        public Result home() {
            return Results.status(201);
        }

        public Result message() {
            return Results.ok().render(message);
        }

        public Result status(@Param("status") Integer status) {
            return Results.status(status).render(message);
        }

        public Result exception() throws Exception {
            throw new Exception("test");
        }

        public Result websocket() {
            return Results.webSocketContinue();
        }
    }
}
