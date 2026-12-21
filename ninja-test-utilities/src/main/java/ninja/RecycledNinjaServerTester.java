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

import ninja.utils.NinjaTestServer;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Uses a single <code>NinjaTestServer</code> per junit test class.  The server
 * is started a single time before the tests of the class and used across all
 * of them, including the ones in <code>&#064;Nested</code> classes.
 * If you're unit tests do not rely on a fresh server then this approach will
 * dramatically increase the speed of your unit tests -- by not starting up
 * and shutting down a ninja test server for each unit test.
 * <p>
 * Classes that extend this class must not run in parallel; use the <code>NinjaTestServer</code> parameter of
 * {@link NinjaServerExtension} for that.
 * 
 * <code>
 * class MyControllerTest extends RecycledNinjaServerTester {
 * 
 *     @Test
 *     void usersIndex() {
 *         String url = withBaseUrl("/users");
 *         // do rest of test...
 *     }
 * 
 * }
 * </code>
 * 
 * @see FreshNinjaServerTester
 * @see NinjaServerExtension
 */
@ExtendWith(NinjaServerExtension.class)
public class RecycledNinjaServerTester extends BaseNinjaServerTester {

    @Override
    public NinjaTestServer getNinjaTestServer() {
        return NinjaServerExtension.currentServer();
    }

}
