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

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.Collections;
import java.util.HashSet;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

import javax.servlet.ReadListener;
import javax.servlet.ServletContext;
import javax.servlet.ServletInputStream;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

import ninja.bodyparser.BodyParserEngineManager;
import ninja.params.ParamParsers;
import ninja.session.FlashScope;
import ninja.session.Session;
import ninja.uploads.FileItem;
import ninja.uploads.FileItemProvider;
import ninja.utils.NinjaConstant;
import ninja.utils.NinjaMode;
import ninja.utils.NinjaProperties;
import ninja.utils.NinjaPropertiesImpl;
import ninja.utils.ResultHandler;
import ninja.validation.Validation;

import org.apache.commons.fileupload.FileCountLimitExceededException;
import org.apache.commons.fileupload.FileItemHeaders;
import org.apache.commons.fileupload.FileItemIterator;
import org.apache.commons.fileupload.FileItemStream;
import org.apache.commons.fileupload.FileUploadBase;
import org.junit.After;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.mockito.Mock;
import org.mockito.junit.MockitoJUnitRunner;

import com.google.common.base.Strings;
import com.google.common.collect.ImmutableMap;
import com.google.common.io.ByteStreams;
import com.google.inject.AbstractModule;
import com.google.inject.Guice;
import com.google.inject.Injector;

/**
 * Parses real multipart bodies through {@link NinjaServletContext#getFileItemIterator()}
 * to check that the default upload limits refuse oversized requests.
 */
@RunWith(MockitoJUnitRunner.class)
public class NinjaServletContextMultipartLimitsTest {
    private static final String BOUNDARY = "----NinjaBoundary";

    private static final int MIB = 1024 * 1024;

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

    private final CountingFileItemProvider fileItemProvider = new CountingFileItemProvider();

    private final AtomicLong bytesRead = new AtomicLong();

    private NinjaServletContext context;

    @After
    public void tearDown() {
        if (context != null) {
            context.cleanup();
        }
    }

    @Test
    public void tooManyPartsAreRefusedByDefault() throws IOException {
        StringBuilder body = new StringBuilder();
        for (int i = 0; i < 1001; i++) {
            body.append(filePart("file", "f" + i + ".txt", ""));
        }
        body.append(closing());
        createContext(Collections.emptyMap(), body.toString().getBytes(UTF_8));

        RuntimeException e = assertParseFails();
        assertTrue(e.getCause() instanceof FileCountLimitExceededException);
        assertEquals(1000, fileItemProvider.created.get());
    }

    @Test
    public void largeFormFieldIsRefusedByDefaultWithoutReadingAllOfIt() throws IOException {
        String first = Strings.repeat("a", 6 * MIB);
        String second = Strings.repeat("b", 20 * MIB);
        byte[] body = (formPart("first", first) + formPart("field", second) + closing()).getBytes(UTF_8);
        createContext(Collections.emptyMap(), body);

        RuntimeException e = assertParseFails();
        assertTrue(e.getCause().getMessage(), e.getCause().getMessage().contains("uploads.max_total_field_size"));
        // The second field may only be read up to the 4 MiB left of the 10 MiB allowance.
        assertTrue("bytes read: " + bytesRead.get(), bytesRead.get() < 11 * MIB);
    }

    @Test
    public void requestLargerThanDefaultTotalSizeIsRefusedBeforeReadingTheBody() throws IOException {
        byte[] body = (formPart("field", "value") + closing()).getBytes(UTF_8);
        createContext(Collections.emptyMap(), body);
        when(httpServletRequest.getHeader(FileUploadBase.CONTENT_LENGTH)).thenReturn("1073741825");

        assertParseFails();
        verify(httpServletRequest, never()).getInputStream();
    }

    @Test
    public void totalSizeIsEnforcedWhileReadingABodyWithoutContentLength() throws IOException {
        byte[] body = (formPart("field", Strings.repeat("a", 200)) + closing()).getBytes(UTF_8);
        createContext(ImmutableMap.of(NinjaConstant.UPLOADS_MAX_TOTAL_SIZE, "100"), body);
        when(httpServletRequest.getContentLength()).thenReturn(-1);

        assertParseFails();
    }

    @Test
    public void totalSizeAboveTheIntegerRangeIsHonoured() throws IOException {
        byte[] body = (formPart("field", "value") + closing()).getBytes(UTF_8);
        createContext(ImmutableMap.of(NinjaConstant.UPLOADS_MAX_TOTAL_SIZE, "5368709120"), body);
        when(httpServletRequest.getHeader(FileUploadBase.CONTENT_LENGTH)).thenReturn("2147483648");

        assertEquals("value", context.getParameter("field"));
    }

    @Test
    public void totalSizeLimitCanBeTurnedOff() throws IOException {
        byte[] body = (formPart("field", "value") + closing()).getBytes(UTF_8);
        createContext(ImmutableMap.of(NinjaConstant.UPLOADS_MAX_TOTAL_SIZE, "-1"), body);
        when(httpServletRequest.getHeader(FileUploadBase.CONTENT_LENGTH)).thenReturn("1073741825");

        assertEquals("value", context.getParameter("field"));
    }

    @Test
    public void limitThatIsNotANumberFailsLoudly() throws IOException {
        byte[] body = (formPart("field", "value") + closing()).getBytes(UTF_8);
        createContext(ImmutableMap.of(NinjaConstant.UPLOADS_MAX_PART_COUNT, "1e3"), body);

        try {
            context.getParameter("field");
            fail("Expected an invalid uploads.max_part_count to be refused");
        } catch (RuntimeException e) {
            assertTrue(e.getMessage(), e.getMessage().contains(NinjaConstant.UPLOADS_MAX_PART_COUNT));
        }
    }

    @Test
    public void formFieldsUpToTheTotalFieldSizeAreKept() throws IOException {
        byte[] body = (formPart("field", "12345") + formPart("other", "67890") + closing()).getBytes(UTF_8);
        createContext(ImmutableMap.of(NinjaConstant.UPLOADS_MAX_TOTAL_FIELD_SIZE, "10"), body);

        assertEquals("12345", context.getParameter("field"));
        assertEquals("67890", context.getParameter("other"));
    }

    @Test
    public void formFieldsOverTheTotalFieldSizeAreRefused() throws IOException {
        byte[] body = (formPart("field", "12345") + formPart("other", "678901") + closing()).getBytes(UTF_8);
        createContext(ImmutableMap.of(NinjaConstant.UPLOADS_MAX_TOTAL_FIELD_SIZE, "10"), body);

        assertParseFails();
    }

    @Test
    public void limitsCanBeTurnedOff() throws IOException {
        StringBuilder body = new StringBuilder();
        for (int i = 0; i < 1001; i++) {
            body.append(filePart("file", "f" + i + ".txt", ""));
        }
        String value = Strings.repeat("a", 10 * MIB + 1);
        body.append(formPart("field", value)).append(closing());
        createContext(ImmutableMap.of(
                NinjaConstant.UPLOADS_MAX_PART_COUNT, "-1",
                NinjaConstant.UPLOADS_MAX_TOTAL_FIELD_SIZE, "-1"), body.toString().getBytes(UTF_8));

        assertEquals(value, context.getParameter("field"));
        assertEquals(1001, fileItemProvider.created.get());
    }

    @Test
    public void fileItemIteratorRefusesTooManyParts() throws Exception {
        String body = filePart("file", "a.txt", "a") + filePart("file", "b.txt", "b") + filePart("file", "c.txt", "c")
                + closing();
        createContext(ImmutableMap.of(NinjaConstant.UPLOADS_MAX_PART_COUNT, "2"), body.getBytes(UTF_8));

        FileItemIterator iterator = context.getFileItemIterator();
        assertTrue(iterator.hasNext());
        iterator.next();
        assertTrue(iterator.hasNext());
        iterator.next();
        try {
            iterator.hasNext();
            fail("Expected the third part to be refused");
        } catch (FileCountLimitExceededException e) {
            assertEquals(2, e.getLimit());
        }
    }

    @Test
    public void fileItemIteratorRefusesTooManyPartsWhenOnlyNextIsCalled() throws Exception {
        String body = filePart("file", "a.txt", "a") + filePart("file", "b.txt", "b") + filePart("file", "c.txt", "c")
                + closing();
        createContext(ImmutableMap.of(NinjaConstant.UPLOADS_MAX_PART_COUNT, "2"), body.getBytes(UTF_8));

        FileItemIterator iterator = context.getFileItemIterator();
        iterator.next();
        iterator.next();
        try {
            iterator.next();
            fail("Expected the third part to be refused");
        } catch (FileCountLimitExceededException e) {
            assertEquals(2, e.getLimit());
        }
    }

    private void createContext(Map<String, String> properties, byte[] body) throws IOException {
        when(httpServletRequest.getContextPath()).thenReturn("");
        when(httpServletRequest.getRequestURI()).thenReturn("/");
        when(httpServletRequest.getMethod()).thenReturn("POST");
        when(httpServletRequest.getContentType()).thenReturn("multipart/form-data; boundary=" + BOUNDARY);
        lenient().when(httpServletRequest.getContentLength()).thenReturn(body.length);
        lenient().when(httpServletRequest.getInputStream()).thenReturn(servletInputStream(body, bytesRead));

        NinjaProperties ninjaProperties = NinjaPropertiesImpl.builder()
                .withMode(NinjaMode.test)
                .overrideProperties(properties)
                .build();
        Injector injector = Guice.createInjector(new AbstractModule() {
            @Override
            protected void configure() {
                bind(NinjaProperties.class).toInstance(ninjaProperties);
                bind(FileItemProvider.class).toInstance(fileItemProvider);
            }
        });

        context = new NinjaServletContext(bodyParserEngineManager, flashScope, ninjaProperties, resultHandler, session,
                validation, injector, new ParamParsers(new HashSet<>()));
        context.init(servletContext, httpServletRequest, httpServletResponse);
    }

    private RuntimeException assertParseFails() {
        try {
            context.getParameter("field");
        } catch (RuntimeException e) {
            assertEquals("Failed to parse multipart request data", e.getMessage());
            return e;
        }
        throw new AssertionError("Expected the multipart request to be refused");
    }

    private static String formPart(String name, String value) {
        return "--" + BOUNDARY + "\r\n"
                + "Content-Disposition: form-data; name=\"" + name + "\"\r\n"
                + "\r\n"
                + value + "\r\n";
    }

    private static String filePart(String name, String fileName, String content) {
        return "--" + BOUNDARY + "\r\n"
                + "Content-Disposition: form-data; name=\"" + name + "\"; filename=\"" + fileName + "\"\r\n"
                + "Content-Type: text/plain\r\n"
                + "\r\n"
                + content + "\r\n";
    }

    private static String closing() {
        return "--" + BOUNDARY + "--\r\n";
    }

    private static ServletInputStream servletInputStream(byte[] bytes, AtomicLong bytesRead) {
        ByteArrayInputStream in = new ByteArrayInputStream(bytes);
        return new ServletInputStream() {
            @Override
            public boolean isFinished() {
                return in.available() == 0;
            }

            @Override
            public boolean isReady() {
                return true;
            }

            @Override
            public void setReadListener(ReadListener readListener) {
            }

            @Override
            public int read() {
                int b = in.read();
                if (b >= 0) {
                    bytesRead.incrementAndGet();
                }
                return b;
            }

            @Override
            public int read(byte[] b, int off, int len) {
                int n = in.read(b, off, len);
                if (n > 0) {
                    bytesRead.addAndGet(n);
                }
                return n;
            }
        };
    }

    /**
     * Reads each file part to the end without keeping it, and counts the parts it was given.
     */
    private static class CountingFileItemProvider implements FileItemProvider {
        private final AtomicInteger created = new AtomicInteger();

        @Override
        public FileItem create(FileItemStream item) {
            created.incrementAndGet();
            try (InputStream in = item.openStream()) {
                ByteStreams.exhaust(in);
            } catch (IOException e) {
                throw new RuntimeException(e);
            }
            return new FileItem() {
                @Override
                public String getFileName() {
                    return null;
                }

                @Override
                public InputStream getInputStream() {
                    return null;
                }

                @Override
                public File getFile() {
                    return null;
                }

                @Override
                public String getContentType() {
                    return null;
                }

                @Override
                public FileItemHeaders getHeaders() {
                    return null;
                }

                @Override
                public void cleanup() {
                }
            };
        }
    }
}
