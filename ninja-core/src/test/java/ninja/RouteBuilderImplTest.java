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

import com.google.common.base.Splitter;
import com.google.inject.Injector;
import com.google.inject.Provider;
import java.util.List;
import java.util.function.UnaryOperator;
import java.util.stream.Stream;
import ninja.utils.MethodReference;
import ninja.utils.NinjaBaseDirectoryResolver;
import ninja.utils.NinjaConstant;
import ninja.utils.NinjaProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.hamcrest.CoreMatchers.*;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.anEmptyMap;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Named.named;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RouteBuilderImplTest {
    @Mock
    private Injector injector;

    @Mock
    private NinjaProperties ninjaProperties;

    private NinjaBaseDirectoryResolver ninjaBaseDirectoryResolver;

    private RouteBuilderImpl routeBuilder;

    @BeforeEach
    void before() {
        ninjaBaseDirectoryResolver = new NinjaBaseDirectoryResolver(ninjaProperties);
        routeBuilder = new RouteBuilderImpl(ninjaProperties, ninjaBaseDirectoryResolver);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource
    void matchesItsHttpMethod(String httpMethod, UnaryOperator<RouteBuilderImpl> withHttpMethod) {
        withHttpMethod.apply(routeBuilder).route("/index");

        assertTrue(buildRoute(routeBuilder).matches(httpMethod, "/index"));
    }

    static Stream<Arguments> matchesItsHttpMethod() {
        return Stream.of(
                httpMethod("GET", RouteBuilderImpl::GET),
                httpMethod("POST", RouteBuilderImpl::POST),
                httpMethod("PUT", RouteBuilderImpl::PUT),
                httpMethod("OPTIONS", RouteBuilderImpl::OPTIONS),
                httpMethod("HEAD", RouteBuilderImpl::HEAD),
                httpMethod("PROPFIND", builder -> builder.METHOD("PROPFIND")),
                httpMethod("WS", RouteBuilderImpl::WS));
    }

    private static Arguments httpMethod(String httpMethod, UnaryOperator<RouteBuilderImpl> withHttpMethod) {
        return arguments(httpMethod, withHttpMethod);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/index", "/stylesheet.css", "/public/stylesheet.css", "/public/bootstrap.js"})
    void catchAllRegexMatchesEveryPath(String path) {
        routeBuilder.GET().route("/.*");

        assertTrue(buildRoute(routeBuilder).matches("GET", path));
    }

    @ParameterizedTest(name = "{0} matches {1}")
    @CsvSource(delimiter = '|', textBlock = """
            # placeholders
            /{name}/dashboard                                  | /John/dashboard                       | name=John
            /{name}/{id}/dashboard                             | /John/20/dashboard                    | name=John, id=20
            /blah/{id}/{id2}/{id3}/morestuff/at/the/end        | /blah/id/id2/id3/morestuff/at/the/end | id=id, id2=id2, id3=id3
            # a regex next to a placeholder
            /John/{id}/.*                                      | /John/20/dashboard                    | id=20
            /John/{id}/.*                                      | /John/20/admin                        | id=20
            /John/{id}/.*                                      | /John/20/mock                         | id=20
            # a regex inside a placeholder
            /assets/{file: .*}                                 | /assets/css/app.css                   | file=css/app.css
            /assets/{file: .*}                                 | /assets/javascripts/main.js           | file=javascripts/main.js
            /assets/{file: .*}                                 | /assets/robots.txt                    | file=robots.txt
            /{name: .+}/photos/{id: [0-9]+}                    | /John/photos/2201                     | name=John, id=2201
            # escapes in a regex
            /customers/\\d+                                    | /customers/1234                       | ''
            /customers/{id: \\d+}                              | /customers/1234                       | id=1234
            # a point in the path
            /blah/{id}/myname                                  | /blah/my.id/myname                    | id=my.id
            /blah/{id}                                         | /blah/my.id                           | id=my.id
            /blah/{id}/.*                                      | /blah/my.id/and/some/more/stuff       | id=my.id
            /blah/{id}/.*                                      | /blah/my.id/                          | id=my.id
            # an encoded slash does not end a parameter
            /blah/{id}/.*                                      | /blah/my%2fid/and/some/more/stuff     | id=my%2fid
            """)
    void matchesPathAndExtractsParameters(String uri, String path, String parameters) {
        routeBuilder.GET().route(uri);
        Route route = buildRoute(routeBuilder);

        assertTrue(route.matches("GET", path));
        assertEquals(
                Splitter.on(", ").omitEmptyStrings().withKeyValueSeparator("=").split(parameters),
                route.getPathParametersEncoded(path));
    }

    @ParameterizedTest(name = "{0} does not match {1}")
    @CsvSource(delimiter = '|', textBlock = """
            /{name}/dashboard                           | /dashboard
            /{name}/{id}/dashboard                      | /dashboard
            /{name: .+}/photos/{id: [0-9]+}             | John/photos/first
            /blah/{id}/{id2}/{id3}/morestuff/at/the/end | /blah/id/id2/id3/morestuff/at/the
            /blah/{id}/myname                           | /blah/my.id/myname/should_not_match
            /blah/{id}/.*                               | /blah/my.id
            /customers/\\d+                             | /customers/12ab
            /customers/{id: \\d+}                       | /customers/12x
            """)
    void doesNotMatchPath(String uri, String path) {
        routeBuilder.GET().route(uri);
        Route route = buildRoute(routeBuilder);

        assertFalse(route.matches("GET", path));
        assertThat(route.getPathParametersEncoded(path), is(anEmptyMap()));
    }

    @Test
    void routeToAResult() {
        String template = "/directly_result/stuff";
        routeBuilder.GET().route("/directly_result/route").with(Results.html().template(template));

        Route route = routeBuilder.buildRoute(injector);

        assertTrue(route.matches("GET", "/directly_result/route"));
        assertEquals(template, route.getFilterChain().next(mock(Context.class)).getTemplate());
    }

    @Test
    void routeToAnUnknownControllerMethodCannotBeBuilt() {
        routeBuilder.GET().route("/failure").with(MockController.class, "DoesNotExist");

        assertThrows(IllegalStateException.class, () -> routeBuilder.buildRoute(injector));
    }

    @Test
    void routeToAMethodReferenceObject() {
        routeBuilder.GET().route("/method_reference").with(new MethodReference(MockController.class, "execute"));

        Route route = routeBuilder.buildRoute(injector);
        assertTrue(route.matches("GET", "/method_reference"));

        assertThat(route.getControllerClass(), is(MockController.class));
    }

    private Route buildRoute(RouteBuilderImpl builder) {
        builder.with(MockController.class, "execute");
        return builder.buildRoute(injector);
    }

    public static class MockController {
        public Result execute() {
            return null;
        }
        public Result execute2(Context context) {
            return null;
        }
        static public Result execute3(Context context) {
            return null;
        }
    }

    @Test
    void routeToAnyInstanceMethodReference() {
        routeBuilder.GET().route("/execute").with(MockController::execute);
        Route route = routeBuilder.buildRoute(injector);

        assertTrue(route.matches("GET", "/execute"));
        assertThat(route.getControllerClass(), is(MockController.class));
        assertThat(route.getControllerMethod().getName(), is("execute"));
    }

    @Test
    void routeToSpecificInstanceMethodReference() {
        MockController controller = new MockController();

        routeBuilder.GET().route("/execute").with(controller::execute);
        Route route = routeBuilder.buildRoute(injector);

        assertTrue(route.matches("GET", "/execute"));
        assertThat(route.getControllerMethod().toString(), containsString(this.getClass().getCanonicalName()));
        assertThat(route.getControllerMethod().getName(), is("apply"));
    }

    @Test
    void routeToStaticMethodReference() {
        routeBuilder.GET().route("/execute").with(MockController::execute3);
        Route route = routeBuilder.buildRoute(injector);

        assertTrue(route.matches("GET", "/execute"));
        assertThat(route.getControllerClass(), is(MockController.class));
        assertThat(route.getControllerMethod().getName(), is("execute3"));
    }

    @Test
    @SuppressWarnings("Convert2Lambda")
    void routeToAnonymousClassReference() {
        routeBuilder.GET().route("/execute").with(new ControllerMethods.ControllerMethod0() {
            @Override
            public Result apply() {
                return Results.redirect("/");
            }
        });

        Route route = routeBuilder.buildRoute(injector);

        assertTrue(route.matches("GET", "/execute"));
        assertThat(route.getControllerClass().isAnonymousClass(), is(true));
        assertThat(route.getControllerMethod().getName(), is("apply"));
    }

    @Test
    void routeToAnonymousMethodReference() {
        routeBuilder.GET().route("/execute").with(() -> Results.redirect("/"));
        Route route = routeBuilder.buildRoute(injector);

        assertTrue(route.matches("GET", "/execute"));
        // should be a class within this test class as a real lambda
        assertThat(route.getControllerMethod().toString(), containsString(this.getClass().getCanonicalName()));
        assertThat(route.getControllerMethod().getName(), is("apply"));
    }

    private static class DummyFilter implements Filter {
        int executed = 0;
        @Override
        public Result filter(FilterChain filterChain, Context context) {
            executed++;
            return filterChain.next(context);
        }
    }

    private static class DummyFilter2 extends DummyFilter {}

    private <T extends DummyFilter> T provideFilter(Class<T> filterClass, T filter) {
        Provider<T> filterProvider = mock(Provider.class);
        when(injector.getProvider(filterClass)).thenReturn(filterProvider);
        when(filterProvider.get()).thenReturn(filter);
        return filter;
    }

    private void assertRunsOnce(DummyFilter filter, Result expectedResult) {
        Result result = routeBuilder.buildRoute(injector).getFilterChain().next(mock(Context.class));

        assertThat(result, is(expectedResult));
        assertThat(filter.executed, is(1));
    }

    /** The com.example package has a conf.Filters class. */
    private RouteBuilderImpl routeBuilderWithConfFilters() {
        when(ninjaProperties.get(NinjaConstant.APPLICATION_MODULES_BASE_PACKAGE)).thenReturn("com.example");
        return new RouteBuilderImpl(ninjaProperties, new NinjaBaseDirectoryResolver(ninjaProperties));
    }

    @Test
    void runsTheGlobalFiltersOfConfFilters() {
        routeBuilder = routeBuilderWithConfFilters();
        DummyFilter dummyFilter = provideFilter(DummyFilter.class, new DummyFilter());
        Result expectedResult = mock(Result.class);
        when(injector.getInstance(com.example.conf.Filters.class))
                .thenReturn(new com.example.conf.Filters(DummyFilter.class));

        routeBuilder.GET().route("/").with(() -> expectedResult);

        assertRunsOnce(dummyFilter, expectedResult);
        verify(injector).getInstance(com.example.conf.Filters.class);
    }

    @Test
    void globalFiltersOfTheRouteReplaceTheOnesOfConfFilters() {
        routeBuilder = routeBuilderWithConfFilters();
        DummyFilter2 dummyFilter2 = provideFilter(DummyFilter2.class, new DummyFilter2());
        Result expectedResult = mock(Result.class);

        routeBuilder.GET().route("/").globalFilters(DummyFilter2.class).with(() -> expectedResult);

        assertRunsOnce(dummyFilter2, expectedResult);
        verify(injector, never()).getProvider(DummyFilter.class);
        verify(injector).getProvider(DummyFilter2.class);
    }

    @ParameterizedTest
    @MethodSource
    void runsTheFiltersOfTheRoute(UnaryOperator<RouteBuilder> withFilter) {
        DummyFilter dummyFilter = provideFilter(DummyFilter.class, new DummyFilter());
        Result expectedResult = mock(Result.class);

        withFilter.apply(routeBuilder.GET().route("/")).with(() -> expectedResult);

        assertRunsOnce(dummyFilter, expectedResult);
    }

    static Stream<Named<UnaryOperator<RouteBuilder>>> runsTheFiltersOfTheRoute() {
        return Stream.of(
                named("filters(class)", route -> route.filters(DummyFilter.class)),
                named("filters(list)", route -> route.filters(List.of(DummyFilter.class))),
                named("globalFilters(class)", route -> route.globalFilters(DummyFilter.class)),
                named("globalFilters(list)", route -> route.globalFilters(List.of(DummyFilter.class))));
    }

}
