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

package ninja.utils;

import java.util.Optional;
import ninja.Context;
import ninja.Result;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class HttpCacheToolkitImplTest {
    @Mock
    NinjaProperties ninjaProperties;

    @Mock
    Result result;

    @Mock
    Context context;

    @InjectMocks
    HttpCacheToolkitImpl httpCacheToolkit;

    @ParameterizedTest
    @CsvSource(textBlock = """
            etag_xyz, etag_xyz,          false
            etag_xyz, etag_xyz_modified, true
            """)
    void etagDecidesWhetherItIsModified(String ifNoneMatch, String etag, boolean expected) {
        when(context.getHeader(HttpHeaderConstants.IF_NONE_MATCH)).thenReturn(ifNoneMatch);

        assertEquals(expected, httpCacheToolkit.isModified(Optional.of(etag), Optional.of(0L), context));
    }

    @ParameterizedTest
    @CsvSource(textBlock = """
            # If-Modified-Since,             last modified, expected
            ,                                0,             true
            'Thu, 01 Jan 1970 00:00:00 GMT', 1000,          true
            'Thu, 01 Jan 1970 00:00:00 GMT', 0,             false
            'Thu, 01 Jan 1971 00:00:00 GMT', 0,             false
            STRANGE_TIMESTAMP,               0,             true
            """)
    void withoutAnEtagTheTimestampDecides(String ifModifiedSince, long lastModified, boolean expected) {
        when(context.getHeader(HttpHeaderConstants.IF_NONE_MATCH)).thenReturn(null);
        when(context.getHeader(HttpHeaderConstants.IF_MODIFIED_SINCE)).thenReturn(ifModifiedSince);

        assertEquals(expected, httpCacheToolkit.isModified(Optional.of("etag_xyz_modified"), Optional.of(lastModified), context));
    }

    @Test
    void disablesCachingOutsideOfProduction() {
        when(ninjaProperties.isProd()).thenReturn(false);

        httpCacheToolkit.addEtag(context, result, 0L);

        verify(result).addHeader(HttpHeaderConstants.CACHE_CONTROL, "no-cache");
    }

    @ParameterizedTest
    @CsvSource({"1234, max-age=1234", "0, no-cache"})
    void usesTheConfiguredMaxAgeInProduction(String maxAge, String expectedCacheControl) {
        when(ninjaProperties.isProd()).thenReturn(true);
        when(ninjaProperties.getWithDefault(NinjaConstant.HTTP_CACHE_CONTROL, NinjaConstant.HTTP_CACHE_CONTROL_DEFAULT))
                .thenReturn(maxAge);

        httpCacheToolkit.addEtag(context, result, 0L);

        verify(result).addHeader(HttpHeaderConstants.CACHE_CONTROL, expectedCacheControl);
    }

    @Test
    void doesNotAddAnEtagWhenItIsTurnedOff() {
        useEtag(false);

        httpCacheToolkit.addEtag(context, result, 0L);

        verify(result).addHeader(HttpHeaderConstants.CACHE_CONTROL, "no-cache");
        verify(result, never()).addHeader(eq(HttpHeaderConstants.ETAG), anyString());
    }

    @Test
    void addsAnEtagWhenItIsTurnedOn() {
        useEtag(true);

        httpCacheToolkit.addEtag(context, result, 1234L);

        verify(result).addHeader(HttpHeaderConstants.CACHE_CONTROL, "no-cache");
        verify(result).addHeader(HttpHeaderConstants.ETAG, "\"1234\"");
    }

    @Test
    void answersNotModifiedWhenTheEtagMatches() {
        useEtag(true);
        when(context.getMethod()).thenReturn("GET");
        when(context.getHeader(HttpHeaderConstants.IF_NONE_MATCH)).thenReturn("\"1234\"");

        httpCacheToolkit.addEtag(context, result, 1234L);

        verify(result).status(Result.SC_304_NOT_MODIFIED);
    }

    @Test
    void addsLastModifiedWhenTheEtagDoesNotMatch() {
        useEtag(true);
        lenient().when(context.getMethod()).thenReturn("GET");
        when(context.getHeader(HttpHeaderConstants.IF_NONE_MATCH)).thenReturn("\"12___34\"");

        httpCacheToolkit.addEtag(context, result, 1234L);

        verify(result, never()).status(Result.SC_304_NOT_MODIFIED);
        verify(result).addHeader(HttpHeaderConstants.LAST_MODIFIED, DateUtil.formatForHttpHeader(1234L));
    }

    private void useEtag(boolean useEtag) {
        when(ninjaProperties.isProd()).thenReturn(true);
        when(ninjaProperties.getWithDefault(NinjaConstant.HTTP_CACHE_CONTROL, NinjaConstant.HTTP_CACHE_CONTROL_DEFAULT))
                .thenReturn("0");
        when(ninjaProperties.getBooleanWithDefault(NinjaConstant.HTTP_USE_ETAG, NinjaConstant.HTTP_USE_ETAG_DEFAULT))
                .thenReturn(useEtag);
    }
}
