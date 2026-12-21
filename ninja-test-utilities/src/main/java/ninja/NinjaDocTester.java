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

import org.doctester.DocTester;
import org.doctester.testbrowser.Url;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

import com.google.inject.Injector;

/**
 * Superclass for doctests that require a running server. Uses {@link NinjaTest} for the server
 * stuff.
 * <p>
 * DocTester marks its own lifecycle methods with JUnit 4 annotations, which Jupiter ignores. This class calls
 * them instead.
 * 
 * @author hschuetz
 * 
 */
public abstract class NinjaDocTester extends DocTester {
    private NinjaTestServer ninjaTestServer;

    public NinjaDocTester() {
    }

    @BeforeEach
    public final void startServerInTestMode() {
        setClassNameForDocTesterOutputFile(getClass().getName());
        setupForTestCaseMethod();
        ninjaTestServer = NinjaTestServer.builder().build();
    }

    @AfterEach
    public final void shutdownServer() {
        if (ninjaTestServer != null) {
            ninjaTestServer.shutdown();
        }
    }

    @AfterAll
    static void writeDocumentation() {
        finishDocTest();
    }

    @Override
    public Url testServerUrl() {
        return Url.host(ninjaTestServer.getServerUrl());
    }
    
    public Injector getInjector() {
        return ninjaTestServer.getInjector();
    }

}
