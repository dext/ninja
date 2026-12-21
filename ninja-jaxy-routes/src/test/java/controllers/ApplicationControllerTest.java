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

package controllers;

import com.google.inject.Injector;
import com.google.inject.Provider;
import java.util.List;
import ninja.NinjaDocTester;
import ninja.Route;
import ninja.RouteBuilderImpl;
import ninja.RouterImpl;
import ninja.utils.NinjaBaseDirectoryResolver;
import ninja.utils.NinjaMode;
import ninja.utils.NinjaProperties;
import ninja.utils.NinjaPropertiesImpl;
import org.doctester.testbrowser.Request;
import org.doctester.testbrowser.Response;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import testapplication.conf.Routes;
import testapplication.controllers.ApplicationController;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ApplicationControllerTest extends NinjaDocTester {
    @Mock
    Injector injector;

    @Mock
    Provider<RouteBuilderImpl> routeBuilderImplProvider;

    private final NinjaBaseDirectoryResolver ninjaBaseDirectoryResolver =
            new NinjaBaseDirectoryResolver(mock(NinjaProperties.class));

    @ParameterizedTest(name = "{0} {1}")
    @CsvSource({
            "GET, /base/middle/app/get, get works.",
            "GET, /0/1/2/get, get works.",
            "PUT, /base/middle/app/put, put works.",
            "PUT, /0/1/2/put, put works.",
            "POST, /base/middle/app/post, post works.",
            "POST, /0/1/2/post, post works.",
            "DELETE, /base/middle/app/delete, delete works.",
            "DELETE, /0/1/2/delete, delete works.",
            "GET, /base/middle/app/mode/test, test mode works.",
            "GET, /0/1/2/mode/test, test mode works.",
            "GET, /base/middle/app/mode/dev/and/test, dev and test works.",
            "GET, /0/1/2/mode/dev/and/test, dev and test works.",
            "GET, /base/middle/app/mode/prod/and/test, prod and test works.",
            "GET, /0/1/2/mode/prod/and/test, prod and test works.",
            "GET, /base/middle/app/, route without method path works.",
            "GET, /sub/get, sub get works."
    })
    void routeWorks(String httpMethod, String path, String expectedPayload) {
        Response response = makeRequest(request(httpMethod).url(testServerUrl().path(path)));

        assertEquals(expectedPayload, response.payload);
    }

    private static Request request(String httpMethod) {
        return switch (httpMethod) {
            case "GET" -> Request.GET();
            case "PUT" -> Request.PUT();
            case "POST" -> Request.POST();
            case "DELETE" -> Request.DELETE();
            default -> throw new IllegalArgumentException(httpMethod);
        };
    }

    // The server runs in test mode, so the routes for dev and prod only do not exist.
    @ParameterizedTest
    @ValueSource(strings = {
            "/base/middle/app/mode/dev",
            "/0/1/2/mode/dev",
            "/base/middle/app/mode/prod",
            "/0/1/2/mode/prod",
            "/not/get"
    })
    void routeDoesNotExist(String path) {
        Response response = makeRequest(Request.GET().url(testServerUrl().path(path)));

        assertEquals(404, response.httpStatus);
    }

    @Test
    void routeOrdering() {
        List<Route> routes = compiledRouter(testModeProperties()).getRoutes();

        assertEquals("/base/middle/app/get", routes.get(0).getUri());
        assertEquals("/base/middle/app/put", routes.get(8).getUri());
        assertEquals("/base/middle/app/post", routes.get(16).getUri());
    }

    @Test
    void missingKeyedRoute() {
        RouterImpl router = compiledRouter(testModeProperties());

        assertNull(router.getReverseRoute(ApplicationController.class, "testKeyedRoute"));
    }

    @Test
    void hasKeyedRoute() {
        NinjaPropertiesImpl ninjaProperties = testModeProperties();
        ninjaProperties.setProperty("testkey", "true");
        RouterImpl router = compiledRouter(ninjaProperties);

        assertEquals("/base/middle/app/keyTest", router.getReverseRoute(ApplicationController.class, "testKeyedRoute"));
    }

    private static NinjaPropertiesImpl testModeProperties() {
        return NinjaPropertiesImpl.builder().withMode(NinjaMode.test).build();
    }

    private RouterImpl compiledRouter(NinjaPropertiesImpl ninjaProperties) {
        when(routeBuilderImplProvider.get())
                .thenAnswer(invocation -> new RouteBuilderImpl(ninjaProperties, ninjaBaseDirectoryResolver));
        RouterImpl router = new RouterImpl(injector, ninjaProperties, null, routeBuilderImplProvider);
        new Routes(ninjaProperties).init(router);
        router.compileRoutes();
        return router;
    }
}
