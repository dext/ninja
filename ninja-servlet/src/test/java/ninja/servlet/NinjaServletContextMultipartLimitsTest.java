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

import com.google.common.io.ByteStreams;
import com.google.inject.AbstractModule;
import com.google.inject.Guice;
import com.google.inject.Injector;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import javax.servlet.ServletContext;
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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static java.nio.charset.StandardCharsets.UTF_8;
import static ninja.servlet.MultipartBodies.closing;
import static ninja.servlet.MultipartBodies.filePart;
import static ninja.servlet.MultipartBodies.formPart;
import static ninja.servlet.MultipartBodies.servletInputStream;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.lessThan;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Parses real multipart bodies through {@link NinjaServletContext#getFileItemIterator()}
 * to check that the default upload limits refuse oversized requests.
 */
@ExtendWith(MockitoExtension.class)
class NinjaServletContextMultipartLimitsTest {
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

    @AfterEach
    void tearDown() {
        if (context != null) {
            context.cleanup();
        }
    }

    @Test
    void tooManyPartsAreRefusedByDefault() throws IOException {
        StringBuilder body = new StringBuilder();
        for (int i = 0; i < 1001; i++) {
            body.append(filePart("file", "f" + i + ".txt", ""));
        }
        body.append(closing());
        createContext(Map.of(), body.toString().getBytes(UTF_8));

        RuntimeException e = assertParseFails();
        assertInstanceOf(FileCountLimitExceededException.class, e.getCause());
        assertEquals(1000, fileItemProvider.created.get());
    }

    @Test
    void largeFormFieldIsRefusedByDefaultWithoutReadingAllOfIt() throws IOException {
        String first = "a".repeat(6 * MIB);
        String second = "b".repeat(20 * MIB);
        byte[] body = (formPart("first", first) + formPart("field", second) + closing()).getBytes(UTF_8);
        createContext(Map.of(), body);

        RuntimeException e = assertParseFails();
        assertThat(e.getCause().getMessage(), containsString("uploads.max_total_field_size"));
        // The second field may only be read up to the 4 MiB left of the 10 MiB allowance.
        assertThat(bytesRead.get(), lessThan(11L * MIB));
    }

    @Test
    void requestLargerThanDefaultTotalSizeIsRefusedBeforeReadingTheBody() throws IOException {
        byte[] body = (formPart("field", "value") + closing()).getBytes(UTF_8);
        createContext(Map.of(), body);
        when(httpServletRequest.getHeader(FileUploadBase.CONTENT_LENGTH)).thenReturn("1073741825");

        assertParseFails();
        verify(httpServletRequest, never()).getInputStream();
    }

    @Test
    void totalSizeIsEnforcedWhileReadingABodyWithoutContentLength() throws IOException {
        byte[] body = (formPart("field", "a".repeat(200)) + closing()).getBytes(UTF_8);
        createContext(Map.of(NinjaConstant.UPLOADS_MAX_TOTAL_SIZE, "100"), body);
        when(httpServletRequest.getContentLength()).thenReturn(-1);

        assertParseFails();
    }

    @Test
    void totalSizeAboveTheIntegerRangeIsHonoured() throws IOException {
        byte[] body = (formPart("field", "value") + closing()).getBytes(UTF_8);
        createContext(Map.of(NinjaConstant.UPLOADS_MAX_TOTAL_SIZE, "5368709120"), body);
        when(httpServletRequest.getHeader(FileUploadBase.CONTENT_LENGTH)).thenReturn("2147483648");

        assertEquals("value", context.getParameter("field"));
    }

    @Test
    void totalSizeLimitCanBeTurnedOff() throws IOException {
        byte[] body = (formPart("field", "value") + closing()).getBytes(UTF_8);
        createContext(Map.of(NinjaConstant.UPLOADS_MAX_TOTAL_SIZE, "-1"), body);
        when(httpServletRequest.getHeader(FileUploadBase.CONTENT_LENGTH)).thenReturn("1073741825");

        assertEquals("value", context.getParameter("field"));
    }

    @Test
    void limitThatIsNotANumberFailsLoudly() throws IOException {
        byte[] body = (formPart("field", "value") + closing()).getBytes(UTF_8);
        createContext(Map.of(NinjaConstant.UPLOADS_MAX_PART_COUNT, "1e3"), body);

        RuntimeException e = assertThrows(RuntimeException.class, () -> context.getParameter("field"));
        assertThat(e.getMessage(), containsString(NinjaConstant.UPLOADS_MAX_PART_COUNT));
    }

    @Test
    void formFieldsUpToTheTotalFieldSizeAreKept() throws IOException {
        byte[] body = (formPart("field", "12345") + formPart("other", "67890") + closing()).getBytes(UTF_8);
        createContext(Map.of(NinjaConstant.UPLOADS_MAX_TOTAL_FIELD_SIZE, "10"), body);

        assertEquals("12345", context.getParameter("field"));
        assertEquals("67890", context.getParameter("other"));
    }

    @Test
    void formFieldsOverTheTotalFieldSizeAreRefused() throws IOException {
        byte[] body = (formPart("field", "12345") + formPart("other", "678901") + closing()).getBytes(UTF_8);
        createContext(Map.of(NinjaConstant.UPLOADS_MAX_TOTAL_FIELD_SIZE, "10"), body);

        assertParseFails();
    }

    @Test
    void limitsCanBeTurnedOff() throws IOException {
        StringBuilder body = new StringBuilder();
        for (int i = 0; i < 1001; i++) {
            body.append(filePart("file", "f" + i + ".txt", ""));
        }
        String value = "a".repeat(10 * MIB + 1);
        body.append(formPart("field", value)).append(closing());
        createContext(Map.of(
                NinjaConstant.UPLOADS_MAX_PART_COUNT, "-1",
                NinjaConstant.UPLOADS_MAX_TOTAL_FIELD_SIZE, "-1"), body.toString().getBytes(UTF_8));

        assertEquals(value, context.getParameter("field"));
        assertEquals(1001, fileItemProvider.created.get());
    }

    @Test
    void fileItemIteratorRefusesTooManyParts() throws Exception {
        String body = filePart("file", "a.txt", "a") + filePart("file", "b.txt", "b") + filePart("file", "c.txt", "c")
                + closing();
        createContext(Map.of(NinjaConstant.UPLOADS_MAX_PART_COUNT, "2"), body.getBytes(UTF_8));

        FileItemIterator iterator = context.getFileItemIterator();
        assertTrue(iterator.hasNext());
        iterator.next();
        assertTrue(iterator.hasNext());
        iterator.next();

        FileCountLimitExceededException e = assertThrows(FileCountLimitExceededException.class, iterator::hasNext);
        assertEquals(2, e.getLimit());
    }

    @Test
    void fileItemIteratorRefusesTooManyPartsWhenOnlyNextIsCalled() throws Exception {
        String body = filePart("file", "a.txt", "a") + filePart("file", "b.txt", "b") + filePart("file", "c.txt", "c")
                + closing();
        createContext(Map.of(NinjaConstant.UPLOADS_MAX_PART_COUNT, "2"), body.getBytes(UTF_8));

        FileItemIterator iterator = context.getFileItemIterator();
        iterator.next();
        iterator.next();

        FileCountLimitExceededException e = assertThrows(FileCountLimitExceededException.class, iterator::next);
        assertEquals(2, e.getLimit());
    }

    private void createContext(Map<String, String> properties, byte[] body) throws IOException {
        when(httpServletRequest.getContextPath()).thenReturn("");
        when(httpServletRequest.getRequestURI()).thenReturn("/");
        lenient().when(httpServletRequest.getMethod()).thenReturn("POST");
        when(httpServletRequest.getContentType()).thenReturn(MultipartBodies.CONTENT_TYPE);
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
        RuntimeException e = assertThrows(RuntimeException.class, () -> context.getParameter("field"));
        assertEquals("Failed to parse multipart request data", e.getMessage());
        return e;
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
