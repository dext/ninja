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

import java.util.concurrent.atomic.AtomicReference;

import ninja.utils.NinjaMode;
import ninja.utils.NinjaTestServer;
import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ExtensionContext.Namespace;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolver;
import org.junit.jupiter.api.extension.TestInstanceFactoryContext;
import org.junit.jupiter.api.extension.TestInstancePreConstructCallback;

/**
 * Runs one <code>NinjaTestServer</code> in test mode for a test class and all of its
 * <code>&#064;Nested</code> classes. The server starts before the first <code>&#064;BeforeAll</code> method
 * and stops after the last <code>&#064;AfterAll</code> method.
 * <p>
 * Test methods, lifecycle methods and constructors can ask for the server as a parameter:
 *
 * <pre>
 * &#064;ExtendWith(NinjaServerExtension.class)
 * class UsersControllerTest {
 *     &#064;Test
 *     void usersIndex(NinjaTestServer server) {
 *         String url = server.getBaseUrl() + "/users";
 *         // do rest of test...
 *     }
 * }
 * </pre>
 *
 * @see RecycledNinjaServerTester
 */
@NullMarked
public class NinjaServerExtension implements BeforeAllCallback, TestInstancePreConstructCallback, ParameterResolver {
    private static final Namespace NAMESPACE = Namespace.create(NinjaServerExtension.class);

    // RecycledNinjaServerTester has no ExtensionContext, and its subclasses use the server in field initializers.
    private static final AtomicReference<@Nullable NinjaTestServer> CURRENT_SERVER = new AtomicReference<>();

    @Override
    public void beforeAll(ExtensionContext context) {
        server(context);
    }

    // With Lifecycle.PER_CLASS the test instance is created before beforeAll is called.
    @Override
    public void preConstructTestInstance(TestInstanceFactoryContext factoryContext, ExtensionContext context) {
        server(context);
    }

    @Override
    public boolean supportsParameter(ParameterContext parameterContext, ExtensionContext context) {
        return parameterContext.getParameter().getType() == NinjaTestServer.class && isTheOnlyResolver(context);
    }

    @Override
    public NinjaTestServer resolveParameter(ParameterContext parameterContext, ExtensionContext context) {
        return server(context);
    }

    // A class can have both this extension and NinjaInjectionExtension. JUnit fails when two resolvers support a parameter.
    private boolean isTheOnlyResolver(ExtensionContext context) {
        return context.getStore(NAMESPACE)
                .computeIfAbsent(ParameterResolver.class, key -> this, ParameterResolver.class) == this;
    }

    static @Nullable NinjaTestServer currentServer() {
        return CURRENT_SERVER.get();
    }

    static NinjaTestServer server(ExtensionContext context) {
        return outermostClassContext(context)
                .getStore(NAMESPACE)
                .computeIfAbsent(RunningServer.class, key -> RunningServer.start(), RunningServer.class)
                .server();
    }

    private static ExtensionContext outermostClassContext(ExtensionContext context) {
        ExtensionContext outermost = context;
        while (outermost.getParent().flatMap(ExtensionContext::getTestClass).isPresent()) {
            outermost = outermost.getParent().get();
        }
        return outermost;
    }

    private record RunningServer(NinjaTestServer server) implements AutoCloseable {

        static RunningServer start() {
            NinjaTestServer server = NinjaTestServer.builder().ninjaMode(NinjaMode.test).build();
            CURRENT_SERVER.set(server);
            return new RunningServer(server);
        }

        @Override
        public void close() {
            CURRENT_SERVER.compareAndSet(server, null);
            server.shutdown();
        }
    }
}
