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

package ninja.servlet;

import com.google.inject.Injector;
import controller.DummyControllerForTesting;
import java.util.Optional;
import ninja.Bootstrap;
import ninja.Context;
import ninja.Router;
import ninja.utils.NinjaConstant;
import ninja.utils.NinjaMode;
import ninja.utils.NinjaPropertiesImpl;
import org.junit.jupiter.api.Test;

import static org.hamcrest.CoreMatchers.instanceOf;
import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;

class NinjaServletBootstrapTest {
    @Test
    void picksUpTheServletModuleInTheConfPackage() {
        Injector injector = boot(NinjaPropertiesImpl.builder().withMode(NinjaMode.test).build());

        assertThat(injector.getInstance(Context.class), instanceOf(NinjaServletContext.class));
        assertThat(injector.getInstance(conf.ServletModule.DummyInterfaceForTesting.class),
                instanceOf(conf.ServletModule.DummyClassForTesting.class));
        assertEquals(DummyControllerForTesting.class, controllerFor(injector, "/"));
    }

    @Test
    void picksUpTheServletModuleInACustomBasePackage() {
        NinjaPropertiesImpl ninjaProperties = NinjaPropertiesImpl.builder().withMode(NinjaMode.test).build();
        ninjaProperties.setProperty(NinjaConstant.APPLICATION_MODULES_BASE_PACKAGE, "custom_base_package");

        Injector injector = boot(ninjaProperties);

        assertThat(injector.getInstance(custom_base_package.conf.ServletModule.DummyInterfaceForTesting.class),
                instanceOf(custom_base_package.conf.ServletModule.DummyClassForTesting.class));
        assertEquals(DummyControllerForTesting.class, controllerFor(injector, "/custom_base_package"));
    }

    private static Injector boot(NinjaPropertiesImpl ninjaProperties) {
        Bootstrap bootstrap = new NinjaServletBootstrap(ninjaProperties, Optional.empty());
        bootstrap.boot();
        return bootstrap.getInjector();
    }

    private static Class<?> controllerFor(Injector injector, String uri) {
        return injector.getInstance(Router.class).getRouteFor("GET", uri).getControllerClass();
    }
}
