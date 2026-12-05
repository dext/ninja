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

import static java.nio.charset.StandardCharsets.ISO_8859_1;
import static java.nio.charset.StandardCharsets.UTF_8;
import static ninja.servlet.MultipartBodies.BOUNDARY;
import static ninja.servlet.MultipartBodies.closing;
import static ninja.servlet.MultipartBodies.filePart;
import static ninja.servlet.MultipartBodies.filePartHeader;
import static ninja.servlet.MultipartBodies.servletInputStream;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.concurrent.atomic.AtomicLong;

import javax.servlet.ServletContext;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import ninja.bodyparser.BodyParserEngineManager;
import ninja.params.ParamParsers;
import ninja.session.FlashScope;
import ninja.session.Session;
import ninja.uploads.DiskFileItemProvider;
import ninja.uploads.FileItemProvider;
import ninja.utils.NinjaConstant;
import ninja.utils.NinjaMode;
import ninja.utils.NinjaProperties;
import ninja.utils.NinjaPropertiesImpl;
import ninja.utils.ResultHandler;
import ninja.validation.Validation;

import org.apache.commons.fileupload.FileCountLimitExceededException;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import com.google.common.base.Strings;
import com.google.common.collect.ImmutableMap;
import com.google.inject.AbstractModule;
import com.google.inject.Guice;
import com.google.inject.Injector;

/**
 * Parses real multipart bodies with {@link DiskFileItemProvider} and checks that a request whose
 * parse fails leaves no temp files behind.
 */
@RunWith(MockitoJUnitRunner.class)
public class NinjaServletContextMultipartTempFileTest {
    @Rule
    public TemporaryFolder uploadsFolder = new TemporaryFolder();

    @Mock
    private Session session;

    @Mock
    private FlashScope flashScope;

    @Mock
    private BodyParserEngineManager bodyParserEngineManager;

    @Mock
    private ServletContext servletContext;

    @Mock
    private HttpServletRequest httpServletRequest;

    @Mock
    private HttpServletResponse httpServletResponse;

    @Mock
    private ResultHandler resultHandler;

    @Mock
    private Validation validation;

    private NinjaServletContext context;

    @Test
    public void successfulParseKeepsTempFilesUntilCleanup() throws IOException {
        String body = filePart("file", "a.txt", "aaa") + filePart("file", "b.txt", "bbb") + closing();
        createContext(ImmutableMap.of(), body.getBytes(UTF_8));

        assertEquals(2, context.getParameterAsFileItems("file").size());
        assertEquals(2, tempFiles().length);

        context.cleanup();

        assertNoTempFiles();
    }

    @Test
    public void bodyCutOffInsideAPartHeaderLeavesNoTempFiles() throws IOException {
        String body = filePart("file", "a.txt", "aaa") + "--" + BOUNDARY + "\r\nContent-Disposition: form-da";
        createContext(ImmutableMap.of(), body.getBytes(UTF_8));

        assertParseFailsAndLeavesNoTempFiles();
    }

    @Test
    public void bodyCutOffInsideAFileLeavesNoTempFiles() throws IOException {
        String body = filePart("file", "a.txt", "aaa") + filePartHeader("file", "b.txt") + "only half of the fi";
        createContext(ImmutableMap.of(), body.getBytes(UTF_8));

        assertParseFailsAndLeavesNoTempFiles();
    }

    @Test
    public void singleFileCutOffInsideItsContentLeavesNoTempFile() throws IOException {
        String body = filePartHeader("file", "a.txt") + "only half of the fi";
        createContext(ImmutableMap.of(), body.getBytes(UTF_8));

        assertParseFailsAndLeavesNoTempFiles();
    }

    @Test
    public void fileOverMaxFileSizeLeavesNoTempFile() throws IOException {
        String body = filePart("file", "a.txt", Strings.repeat("a", 100)) + closing();
        createContext(ImmutableMap.of(NinjaConstant.UPLOADS_MAX_FILE_SIZE, "10"), body.getBytes(UTF_8));

        assertParseFailsAndLeavesNoTempFiles();
    }

    @Test
    public void tooManyPartsLeavesNoTempFiles() throws IOException {
        String body = filePart("file", "a.txt", "aaa") + filePart("file", "b.txt", "bbb")
                + filePart("file", "c.txt", "ccc") + closing();
        createContext(ImmutableMap.of(NinjaConstant.UPLOADS_MAX_PART_COUNT, "2"), body.getBytes(UTF_8));

        RuntimeException e = assertParseFailsAndLeavesNoTempFiles();
        assertTrue(e.getCause() instanceof FileCountLimitExceededException);
    }

    @Test
    public void invalidFileNameLeavesNoTempFiles() throws IOException {
        // Commons FileUpload refuses a file name with a NUL character when getName() is called.
        String body = filePart("file", "a.txt", "aaa") + filePart("file", "b.txt\u0000.exe", "bbb") + closing();
        createContext(ImmutableMap.of(), body.getBytes(ISO_8859_1));

        assertParseFailsAndLeavesNoTempFiles();
    }

    private RuntimeException assertParseFailsAndLeavesNoTempFiles() {
        RuntimeException failure = null;
        try {
            context.getParameter("file");
        } catch (RuntimeException e) {
            failure = e;
        }
        if (failure == null) {
            throw new AssertionError("Expected the multipart request to be refused");
        }
        assertNoTempFiles();
        context.cleanup();
        return failure;
    }

    private void assertNoTempFiles() {
        assertEquals(Arrays.toString(tempFiles()), 0, tempFiles().length);
    }

    private File[] tempFiles() {
        return uploadsFolder.getRoot().listFiles();
    }

    private void createContext(Map<String, String> properties, byte[] body) throws IOException {
        when(httpServletRequest.getContextPath()).thenReturn("");
        when(httpServletRequest.getRequestURI()).thenReturn("/");
        when(httpServletRequest.getMethod()).thenReturn("POST");
        when(httpServletRequest.getContentType()).thenReturn(MultipartBodies.CONTENT_TYPE);
        lenient().when(httpServletRequest.getContentLength()).thenReturn(body.length);
        lenient().when(httpServletRequest.getInputStream()).thenReturn(servletInputStream(body, new AtomicLong()));

        Map<String, String> allProperties = new HashMap<>(properties);
        allProperties.put(NinjaConstant.UPLOADS_TEMP_FOLDER, uploadsFolder.getRoot().getAbsolutePath());
        NinjaProperties ninjaProperties = NinjaPropertiesImpl.builder()
                .withMode(NinjaMode.test)
                .overrideProperties(allProperties)
                .build();
        Injector injector = Guice.createInjector(new AbstractModule() {
            @Override
            protected void configure() {
                bind(NinjaProperties.class).toInstance(ninjaProperties);
                bind(FileItemProvider.class).to(DiskFileItemProvider.class);
            }
        });

        context = new NinjaServletContext(bodyParserEngineManager, flashScope, ninjaProperties, resultHandler, session,
                validation, injector, new ParamParsers(new HashSet<>()));
        context.init(servletContext, httpServletRequest, httpServletResponse);
    }

}
