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

import org.jspecify.annotations.NullMarked;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.TestInstancePostProcessor;

/**
 * Injects the members of a test instance from the injector of a running <code>NinjaTestServer</code>. That
 * makes it easy to test service objects and DAOs without calling <code>getInstance()</code> for each of them:
 *
 * <pre>
 * &#064;ExtendWith(NinjaInjectionExtension.class)
 * class DataServiceTest {
 *     &#064;Inject
 *     private ServiceObj serviceObj;
 *
 *     &#064;Test
 *     void savesData() {
 *         // use serviceObj...
 *     }
 * }
 * </pre>
 *
 * The server lives as long as described in {@link NinjaServerExtension} and can be injected as a parameter too.
 */
@NullMarked
public class NinjaInjectionExtension extends NinjaServerExtension implements TestInstancePostProcessor {
    @Override
    public void postProcessTestInstance(Object testInstance, ExtensionContext context) {
        server(context).getInjector().injectMembers(testInstance);
    }
}
