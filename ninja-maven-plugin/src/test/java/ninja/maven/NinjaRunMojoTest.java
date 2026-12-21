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

package ninja.maven;

import ninja.build.RunClassInSeparateJvmMachine;
import ninja.build.WatchAndRestartMachine;
import org.apache.maven.plugin.MojoExecutionException;
import org.apache.maven.plugin.testing.AbstractMojoTestCase;
import org.apache.maven.project.MavenProject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.File;
import java.util.ArrayList;

import static org.codehaus.plexus.PlexusTestCase.getTestFile;
import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anySet;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

@ExtendWith(MockitoExtension.class)
class NinjaRunMojoTest {
    @Mock
    private MavenProject project;

    @Mock
    private RunClassInSeparateJvmMachine machine;

    @Mock
    private WatchAndRestartMachine watcher;

    @Captor
    private ArgumentCaptor<String> mainClassCaptor;

    @Captor
    private ArgumentCaptor<ArrayList<String>> classpathCaptor;

    @Captor
    private ArgumentCaptor<ArrayList<String>> jvmArgumentsCaptor;

    private NinjaRunMojo ninjaRunMojo;

    @BeforeEach
    void setUp() throws Exception {
        File pom = getTestFile("src/test/resources/projects/minimal/pom.xml");
        assertTrue(pom.exists());

        ninjaRunMojo = spy(new MojoLookup().lookupRunMojo(pom));
    }

    @Test
    void failsWithoutTheDirectoryWithCompiledClasses() {
        ninjaRunMojo.buildOutputDirectory = "target/doesnotexist";

        MojoExecutionException e = assertThrows(MojoExecutionException.class, () -> ninjaRunMojo.execute());

        assertThat(e.getMessage(), containsString("Directory with classes does not exist"));
    }

    @Test
    void minimal() throws Exception {
        executeMojo();

        assertThat(jvmArgumentsCaptor.getValue().get(0), is("-Dninja.mode=dev"));
    }

    @Test
    void portProperty() throws Exception {
        ninjaRunMojo.port = 9000;

        executeMojo();

        assertJvmArgumentsStartWith("-Dninja.mode=dev", "-Dninja.port=9000");
    }

    @Test
    void contextProperty() throws Exception {
        ninjaRunMojo.context = "/test";

        executeMojo();

        assertJvmArgumentsStartWith("-Dninja.mode=dev", "-Dninja.context=/test");
    }

    @Test
    void contextPathPropertyIsTheOldNameOfContext() throws Exception {
        ninjaRunMojo.contextPath = "/test";

        executeMojo();

        assertJvmArgumentsStartWith("-Dninja.mode=dev", "-Dninja.context=/test");
    }

    @Test
    void mainClassProperty() throws Exception {
        ninjaRunMojo.mainClass = "this.is.a.class.to.run";

        executeMojo();

        assertThat(mainClassCaptor.getValue(), is("this.is.a.class.to.run"));
    }

    @Test
    void jvmArgsProperty() throws Exception {
        ninjaRunMojo.jvmArgs = "\"This has spaces\" -Dprop=name -XXXX";

        executeMojo();

        assertJvmArgumentsStartWith("-Dninja.mode=dev", "This has spaces", "-Dprop=name", "-XXXX");
    }

    private void executeMojo() throws Exception {
        ninjaRunMojo.buildOutputDirectory = "target/classes";
        ninjaRunMojo.project = project;
        ninjaRunMojo.pluginArtifacts = new ArrayList<>();
        ninjaRunMojo.settleDownMillis = 500L;
        ninjaRunMojo.mode = "dev";
        doReturn(machine).when(ninjaRunMojo).buildRunClassInSeparateJvmMachine(anyString(), mainClassCaptor.capture(),
                classpathCaptor.capture(), jvmArgumentsCaptor.capture(), any());
        doReturn(watcher).when(ninjaRunMojo).buildWatchAndRestartMachine(anySet(), anySet(), anySet(), any());

        ninjaRunMojo.execute();

        verify(machine).restart();
        verify(watcher).run();
    }

    private void assertJvmArgumentsStartWith(String... expected) {
        assertThat(jvmArgumentsCaptor.getValue().subList(0, expected.length), contains(expected));
    }

    /**
     * The Maven test harness has no Jupiter support, so its JUnit 3 base class is only used for the lookup.
     */
    private static class MojoLookup extends AbstractMojoTestCase {
        NinjaRunMojo lookupRunMojo(File pom) throws Exception {
            setUp();
            return (NinjaRunMojo) lookupMojo("run", pom);
        }
    }
}
