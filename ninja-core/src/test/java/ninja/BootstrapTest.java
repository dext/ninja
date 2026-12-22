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

import ninja.cache.Cache;
import ninja.utils.NinjaConstant;
import ninja.utils.NinjaMode;
import ninja.utils.NinjaPropertiesImpl;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import com.google.common.base.Throwables;
import com.google.common.collect.ImmutableMap;

import static org.hamcrest.CoreMatchers.*;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.when;

class BootstrapTest {
    @Test
    void usesNinjaModuleAndRoutesFromTheConfPackage() {
        Bootstrap bootstrap = boot(NinjaPropertiesImpl.builder().withMode(NinjaMode.test).build());

        assertThat(
                "Ninja Boostrap process picks up user supplied conf.Ninja definition",
                bootstrap.getInjector().getInstance(ninja.Ninja.class),
                is(instanceOf(conf.Ninja.class)));

        assertThat(
                "Ninja Boostrap process picks up user supplied Guice module in conf.Module",
                bootstrap.getInjector().getInstance(conf.Module.DummyInterfaceForTesting.class),
                is(instanceOf(conf.Module.DummyClassForTesting.class)));

        Router router = bootstrap.getInjector().getInstance(Router.class);
        Route route = router.getRouteFor("GET", "/");

        assertThat(
                "conf.Routes initialized properly. We get back the class we defined by the route.",
                route.getControllerClass(), is(instanceOf(com.example.controllers.DummyApplication.class.getClass())));
    }

    @Test
    void bootFailsOnUnknownSessionSameSite() {
        NinjaPropertiesImpl ninjaProperties = NinjaPropertiesImpl.builder()
                .withMode(NinjaMode.test)
                .overrideProperties(ImmutableMap.of(NinjaConstant.sessionSameSite, "Laxx"))
                .build();
        Bootstrap bootstrap = new Bootstrap(ninjaProperties, Optional.empty());

        RuntimeException e = assertThrows(RuntimeException.class, bootstrap::boot);

        assertThat(Throwables.getStackTraceAsString(e),
                containsString(NinjaConstant.sessionSameSite + " must be one of Lax, Strict, None or off"));
    }

    @Test
    void routesAreNotCompiledWhenTheApplicationHasNoConfPackage() {
        // This module has a conf package for the other tests, so point Ninja at a base package that does not exist.
        Bootstrap bootstrap = boot(propertiesWithBasePackage("com.doesnotexist"));
        Router router = bootstrap.getInjector().getInstance(Router.class);

        IllegalStateException e = assertThrows(IllegalStateException.class, () -> router.getRouteFor("GET", "/"));

        assertThat(e.getMessage(), containsString("routes not compiled"));
    }

    @Test
    void usesNinjaModuleAndRoutesFromTheConfiguredBasePackage() {
        Bootstrap bootstrap = boot(propertiesWithBasePackage("com.example"));

        assertThat(
                "Ninja Boostrap process picks up user supplied conf.Ninja definition",
                bootstrap.getInjector().getInstance(ninja.Ninja.class),
                is(instanceOf(com.example.conf.Ninja.class)));

        assertThat(
                "Ninja Boostrap process picks up user supplied Guice module in conf.Module",
                bootstrap.getInjector().getInstance(com.example.conf.Module.DummyInterfaceForTesting.class),
                is(instanceOf(com.example.conf.Module.DummyClassForTesting.class)));

        Router router = bootstrap.getInjector().getInstance(Router.class);
        Route route = router.getRouteFor("GET", "/");

        assertThat(
                "conf.Routes initialized properly. We get back the class we defined by the route.",
                route.getControllerClass(), is(instanceOf(com.example.controllers.DummyApplication.class.getClass())));
    }

    @Test
    void frameworkModuleSkipsNinjaClassicModule() {
        Bootstrap bootstrap = boot(propertiesWithBasePackage("com.example.frameworkmodule"));

        Exception e = assertThrows(Exception.class, () -> bootstrap.getInjector().getInstance(Cache.class));

        assertThat(e.getMessage(), containsString("No implementation for Cache was bound"));
    }

    private static Bootstrap boot(NinjaPropertiesImpl ninjaProperties) {
        Bootstrap bootstrap = new Bootstrap(ninjaProperties, Optional.empty());
        bootstrap.boot();
        return bootstrap;
    }

    private static NinjaPropertiesImpl propertiesWithBasePackage(String basePackage) {
        NinjaPropertiesImpl ninjaProperties = spy(NinjaPropertiesImpl.builder().withMode(NinjaMode.test).build());
        when(ninjaProperties.get(NinjaConstant.APPLICATION_MODULES_BASE_PACKAGE)).thenReturn(basePackage);
        return ninjaProperties;
    }
}
