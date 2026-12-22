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

import ninja.utils.HttpCacheToolkit;
import ninja.utils.MimeTypes;
import ninja.utils.NinjaProperties;
import ninja.utils.ResponseStreams;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.io.ByteArrayOutputStream;
import java.io.IOException;

import static org.hamcrest.CoreMatchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AssetsControllerTest {
    @Mock
    private MimeTypes mimeTypes;

    @Mock
    private HttpCacheToolkit httpCacheToolkit;

    @Mock
    private Context contextRenderable;

    @Captor
    private ArgumentCaptor<Result> resultCaptor;

    @Mock
    private ResponseStreams responseStreams;

    @Mock
    private NinjaProperties ninjaProperties;

    private AssetsController assetsController;

    @BeforeEach
    void before() {
        assetsController = createController(new AssetsControllerHelper());
    }

    private AssetsController createController(AssetsControllerHelper assetsControllerHelper) {
        return new AssetsController(assetsControllerHelper, httpCacheToolkit, mimeTypes, ninjaProperties);
    }

    private void render(Result assetResult, Result result) {
        ((Renderable) assetResult.getRenderable()).render(contextRenderable, result);
    }

    private ByteArrayOutputStream captureOutput() throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        when(contextRenderable.finalizeHeadersWithoutFlashAndSessionCookie(any(Result.class))).thenReturn(responseStreams);
        when(responseStreams.getOutputStream()).thenReturn(output);
        return output;
    }

    private int renderedStatusCode() {
        verify(contextRenderable).finalizeHeadersWithoutFlashAndSessionCookie(resultCaptor.capture());
        return resultCaptor.getValue().getStatusCode();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "notAvailable",
            "ninja/Ninja.class",
            "/ninja/Ninja.class",
            "/assets/../../conf/heroku.conf"})
    void serveStaticAnswers404ForAnythingThatIsNotAnAsset(String requestPath) {
        when(contextRenderable.getRequestPath()).thenReturn(requestPath);

        render(assetsController.serveStatic(), Results.ok());

        assertEquals(Result.SC_404_NOT_FOUND, renderedStatusCode());
    }

    @Test
    void serveStaticAnswers404ForADirectory() {
        AssetsControllerHelper assetsControllerHelper = mock(AssetsControllerHelper.class, CALLS_REAL_METHODS);
        assetsController = createController(assetsControllerHelper);
        when(contextRenderable.getRequestPath()).thenReturn("/");

        render(assetsController.serveStatic(), Results.ok());

        verify(assetsControllerHelper).isDirectoryURL(getClass().getResource("/assets/"));
        assertEquals(Result.SC_404_NOT_FOUND, renderedStatusCode());
    }

    @Test
    void serveStaticDoesNotStreamAnUnmodifiedAsset() {
        when(contextRenderable.getRequestPath()).thenReturn("/assets/testasset.txt");
        Result result = Results.ok().status(Result.SC_304_NOT_MODIFIED);

        render(assetsController.serveStatic(), result);

        verify(httpCacheToolkit).addEtag(eq(contextRenderable), eq(result), anyLong());
        assertEquals(Result.SC_304_NOT_MODIFIED, renderedStatusCode());
        verifyNoInteractions(responseStreams);
    }

    @Test
    void devModeAnswers404ForAMissingAsset() {
        when(ninjaProperties.isDev()).thenReturn(true);
        AssetsControllerHelper assetsControllerHelper = mock(AssetsControllerHelper.class, CALLS_REAL_METHODS);
        assetsController = createController(assetsControllerHelper);
        when(contextRenderable.getRequestPath()).thenReturn("/assets/testasset-not-existent.txt");

        render(assetsController.serveStatic(), Results.ok());

        verify(assetsControllerHelper).normalizePathWithoutLeadingSlash("/assets/testasset-not-existent.txt", true);
        assertEquals(Result.SC_404_NOT_FOUND, renderedStatusCode());
    }

    @ParameterizedTest(name = "dev mode: {0}")
    @ValueSource(booleans = {true, false})
    void assetIsServedFromTheClasspathWhenItIsNotInTheFileSystem(boolean devMode) throws Exception {
        when(ninjaProperties.isDev()).thenReturn(devMode);
        AssetsControllerHelper assetsControllerHelper = mock(AssetsControllerHelper.class, CALLS_REAL_METHODS);
        assetsController = createController(assetsControllerHelper);
        when(contextRenderable.getRequestPath()).thenReturn("/assets/testasset.txt");
        captureOutput();

        render(assetsController.serveStatic(), Results.ok());

        verify(assetsControllerHelper).normalizePathWithoutLeadingSlash("/assets/testasset.txt", true);
        assertEquals(Result.SC_200_OK, renderedStatusCode());
    }

    @Test
    void serveStaticStreamsAnAsset() throws Exception {
        Result result = Results.ok();
        when(contextRenderable.getRequestPath()).thenReturn("/assets/testasset.txt");
        when(mimeTypes.getContentType(eq(contextRenderable), anyString())).thenReturn("mimetype");
        ByteArrayOutputStream output = captureOutput();

        render(assetsController.serveStatic(), result);

        verify(httpCacheToolkit).addEtag(eq(contextRenderable), eq(result), anyLong());
        assertEquals(Result.SC_200_OK, renderedStatusCode());
        assertSame(result, resultCaptor.getValue());
        assertEquals("mimetype", result.getContentType());
        assertEquals("testasset", output.toString());
    }

    @Test
    void serveStaticStreamsRobotsTxt() throws Exception {
        Result result = Results.ok();
        when(contextRenderable.getRequestPath()).thenReturn("/robots.txt");
        when(mimeTypes.getContentType(eq(contextRenderable), anyString())).thenReturn("mimetype");
        ByteArrayOutputStream output = captureOutput();

        render(assetsController.serveStatic(), result);

        verify(httpCacheToolkit).addEtag(eq(contextRenderable), eq(result), anyLong());
        assertEquals(Result.SC_200_OK, renderedStatusCode());
        assertSame(result, resultCaptor.getValue());
        assertEquals("mimetype", result.getContentType());
        assertThat(output.toString(), containsString("User-agent: *"));
        assertThat(output.toString(), containsString("Disallow: /"));
    }

    @Test
    void serveWebJarsStreamsAnAsset() throws Exception {
        AssetsControllerHelper assetsControllerHelper = mock(AssetsControllerHelper.class, CALLS_REAL_METHODS);
        assetsController = createController(assetsControllerHelper);
        Result result = Results.ok();
        when(contextRenderable.getRequestPath()).thenReturn("/webjar_asset.txt");
        ByteArrayOutputStream output = captureOutput();

        render(assetsController.serveWebJars(), result);

        assertEquals(Result.SC_200_OK, renderedStatusCode());
        assertSame(result, resultCaptor.getValue());
        assertEquals("webjar_asset", output.toString());
        verify(assetsControllerHelper).normalizePathWithoutLeadingSlash("/webjar_asset.txt", true);
    }
}
