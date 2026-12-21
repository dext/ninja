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
import ninja.params.Param;
import ninja.params.ParamParsers;
import ninja.utils.MethodReference;
import ninja.utils.NinjaBaseDirectoryResolver;
import ninja.utils.NinjaProperties;
import ninja.websockets.WebSockets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ReverseRouterTest {
    private Router router;
    private ReverseRouter reverseRouter;
    private NinjaProperties ninjaProperties;
    private WebSockets webSockets;
    private NinjaBaseDirectoryResolver ninjaBaseDirectoryResolver;
    private Injector injector;
    private Provider<TestController> testControllerProvider;

    @BeforeEach
    void before() {
        ninjaProperties = mock(NinjaProperties.class);
        injector = mock(Injector.class);
        webSockets = mock(WebSockets.class);
        when(webSockets.isEnabled()).thenReturn(true);
        testControllerProvider = mock(Provider.class);
        ninjaBaseDirectoryResolver = new NinjaBaseDirectoryResolver(ninjaProperties);
        when(testControllerProvider.get()).thenReturn(new TestController());
        when(injector.getProvider(TestController.class)).thenReturn(testControllerProvider);
        when(injector.getInstance(ParamParsers.class)).thenReturn(new ParamParsers(Collections.emptySet()));
        Provider<RouteBuilderImpl> routeBuilderImplProvider = mock(Provider.class);
        when(routeBuilderImplProvider.get()).thenAnswer((invocation) -> new RouteBuilderImpl(ninjaProperties, ninjaBaseDirectoryResolver));
        router = new RouterImpl(injector, ninjaProperties, webSockets, routeBuilderImplProvider);
        reverseRouter = new ReverseRouter(ninjaProperties, router);

        router.GET().route("/home").with(TestController::home);
        router.GET().route("/user/{email}/{id: .*}").with(TestController::user);
        router.GET().route("/u{userId: .*}/entries/{entryId: .*}").with(TestController::entry);
        // second route to index should not break reverse routing matching the first
        router.GET().route("/home/index").with(TestController::index);
        router.WS().route("/websocket").with(TestController::websocket);

        router.compileRoutes();
    }

    @Test
    void findsTheRouteOfAMethodReference() {
        assertThat(reverseRouter.with(TestController::home).build(), is("/home"));
    }

    @Test
    void findsTheRouteOfAMethodReferenceObject() {
        assertThat(reverseRouter.with(new MethodReference(TestController.class, "home")).build(), is("/home"));
    }

    @Test
    void findsTheRouteOfAClassAndMethodName() {
        assertThat(reverseRouter.with(TestController.class, "home").build(), is("/home"));
    }

    @Test
    void startsWithTheContextPath() {
        when(ninjaProperties.getContextPath()).thenReturn("/context");

        assertThat(reverseRouter.with(TestController::home).build(), is("/context/home"));
    }

    @Test
    void encodesQueryParamsAndKeepsTheirOrder() {
        String route = reverseRouter.with(TestController::home)
            .queryParam("filter", true)
            .queryParam("a", 1L)
            .queryParam("foo", "bar")
            .queryParam("email", "test@example.com")
            .build();

        assertThat(route, is("/home?filter=true&a=1&foo=bar&email=test%40example.com"));
    }

    @Test
    void leavesRawQueryParamsAsTheyAre() {
        String route = reverseRouter.with(TestController::home)
            .rawQueryParam("email", "test@example.com")
            .build();

        assertThat(route, is("/home?email=test@example.com"));
    }

    @Test
    void rejectsAMethodWithoutRoute() {
        assertThrows(IllegalArgumentException.class, () -> reverseRouter.with(TestController::notfound));
    }

    @Test
    void rejectsAPathParamForARouteWithoutPathParams() {
        ReverseRouter.Builder builder = reverseRouter.with(TestController::home);

        assertThrows(IllegalArgumentException.class, () -> builder.pathParam("id", 1000000L));
    }

    @Test
    void rejectsAPathParamThatIsNotInTheRoute() {
        ReverseRouter.Builder builder = reverseRouter.with(TestController::user);

        assertThrows(IllegalArgumentException.class, () -> builder.pathParam("id2", 1000000L));
    }

    @Test
    void rejectsARouteWithoutItsPathParams() {
        ReverseRouter.Builder builder = reverseRouter.with(TestController::user);

        assertThrows(IllegalArgumentException.class, builder::build);
    }

    @Test
    void rejectsARouteWithoutOneOfItsPathParams() {
        ReverseRouter.Builder builder = reverseRouter.with(TestController::user).pathParam("id", 1000000L);

        assertThrows(IllegalArgumentException.class, builder::build);
    }

    @Test
    void encodesPathParams() {
        String route = reverseRouter.with(TestController::user)
            .pathParam("email", "test@example.com")
            .pathParam("id", 1000000L)
            .build();

        assertThat(route, is("/user/test%40example.com/1000000"));
    }

    @Test
    void leavesRawPathParamsAsTheyAre() {
        String route = reverseRouter.with(TestController::user)
            .rawPathParam("email", "test@example.com")
            .pathParam("id", 1000000L)
            .build();

        assertThat(route, is("/user/test@example.com/1000000"));
    }

    @Test
    void findsTheSecondRoute() {
        String route = reverseRouter.with(TestController::index)
            .build();

        assertThat(route, is("/home/index"));
    }

    @Test
    void buildsAnAbsoluteUrl() {
        String route = reverseRouter.with(TestController::user)
            .absolute("https", "www.greenback.com")
            .pathParam("email", "test@example.com")
            .pathParam("id", 1000000L)
            .build();

        assertThat(route, is("https://www.greenback.com/user/test%40example.com/1000000"));
    }

    @Test
    void absoluteWebSocketUrlUsesWsForHttp() {
        Context context = mock(Context.class);
        when(context.getScheme()).thenReturn("http");
        when(context.getHostname()).thenReturn("www.example.com:8080");

        String route = reverseRouter.with(TestController::websocket)
            .absolute(context)
            .queryParam("a", 1)
            .build();

        assertThat(route, is("ws://www.example.com:8080/websocket?a=1"));
    }

    @Test
    void absoluteWebSocketUrlUsesWssForHttps() {
        Context context = mock(Context.class);
        when(context.getScheme()).thenReturn("https");
        when(context.getHostname()).thenReturn("www.example.com:8080");

        String route = reverseRouter.with(TestController::websocket)
            .absolute(context)
            .build();

        assertThat(route, is("wss://www.example.com:8080/websocket"));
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

        public Result notfound() {
            return Results.ok();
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
