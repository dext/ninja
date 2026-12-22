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

import ninja.diagnostics.DiagnosticError;
import ninja.exceptions.BadRequestException;
import ninja.exceptions.ForbiddenRequestException;
import ninja.exceptions.InternalServerErrorException;
import ninja.exceptions.RequestNotFoundException;
import ninja.i18n.Messages;
import ninja.lifecycle.LifecycleService;
import ninja.utils.Message;
import ninja.utils.NinjaConstant;
import ninja.utils.NinjaProperties;
import ninja.utils.ResultHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.stream.Stream;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.instanceOf;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NinjaDefaultTest {
    @Mock
    private LifecycleService lifecycleService;

    @Mock
    private ResultHandler resultHandler;

    @Mock
    private Router router;

    @Mock
    private Context.Impl contextImpl;

    @Mock
    private Messages messages;

    @Mock
    private Result result;

    @Mock
    private NinjaProperties ninjaProperties;

    @Mock
    private Route route;

    private NinjaDefault ninjaDefault;

    @BeforeEach
    void before() {
        ninjaDefault = spy(new NinjaDefault());
        ninjaDefault.lifecycleService = lifecycleService;
        ninjaDefault.resultHandler = resultHandler;
        ninjaDefault.router = router;
        ninjaDefault.messages = messages;
        ninjaDefault.ninjaProperties = ninjaProperties;

        // Only needed by the tests that log the request.
        lenient().when(contextImpl.getRoute()).thenReturn(route);
        lenient().when(contextImpl.getMethod()).thenReturn("httpMethod");
        lenient().when(contextImpl.getRequestPath()).thenReturn("requestPath");
    }

    private FilterChain routeRequestTo(Route route) {
        FilterChain filterChain = mock(FilterChain.class);
        when(router.getRouteFor("httpMethod", "requestPath")).thenReturn(route);
        when(route.getFilterChain()).thenReturn(filterChain);
        return filterChain;
    }

    private void enableDiagnostics() {
        when(ninjaProperties.isDev()).thenReturn(true);
        when(ninjaProperties.getBooleanWithDefault(NinjaConstant.DIAGNOSTICS_KEY_NAME, true)).thenReturn(true);
    }

    /**
     * The errors that have a page of their own, each with an exception that a route throws and one to get the result for.
     */
    enum ErrorKind {
        INTERNAL_SERVER_ERROR(
                new InternalServerErrorException("That's an InternalServerErrorException that should be handled by onError!"),
                new Exception("not important"),
                (ninja, context, e) -> ninja.getInternalServerErrorResult(context, e, null),
                Result.SC_500_INTERNAL_SERVER_ERROR,
                NinjaConstant.LOCATION_VIEW_HTML_INTERNAL_SERVER_ERROR_KEY,
                NinjaConstant.LOCATION_VIEW_FTL_HTML_INTERNAL_SERVER_ERROR,
                NinjaConstant.I18N_NINJA_SYSTEM_INTERNAL_SERVER_ERROR_TEXT_KEY,
                NinjaConstant.I18N_NINJA_SYSTEM_INTERNAL_SERVER_ERROR_TEXT_DEFAULT),
        BAD_REQUEST(
                new BadRequestException("That's a BadRequest that should be handled by onBadRequest"),
                new BadRequestException("not important"),
                (ninja, context, e) -> ninja.getBadRequestResult(context, (BadRequestException) e),
                Result.SC_400_BAD_REQUEST,
                NinjaConstant.LOCATION_VIEW_HTML_BAD_REQUEST_KEY,
                NinjaConstant.LOCATION_VIEW_FTL_HTML_BAD_REQUEST,
                NinjaConstant.I18N_NINJA_SYSTEM_BAD_REQUEST_TEXT_KEY,
                NinjaConstant.I18N_NINJA_SYSTEM_BAD_REQUEST_TEXT_DEFAULT),
        FORBIDDEN(
                new ForbiddenRequestException("That's a ForbiddenRequest that should be handled by onForbiddenRequest"),
                new ForbiddenRequestException("not important"),
                (ninja, context, e) -> ninja.getForbiddenResult(context, (ForbiddenRequestException) e),
                Result.SC_403_FORBIDDEN,
                NinjaConstant.LOCATION_VIEW_HTML_FORBIDDEN_KEY,
                NinjaConstant.LOCATION_VIEW_FTL_HTML_FORBIDDEN,
                NinjaConstant.I18N_NINJA_SYSTEM_FORBIDDEN_REQUEST_TEXT_KEY,
                NinjaConstant.I18N_NINJA_SYSTEM_FORBIDDEN_REQUEST_TEXT_DEFAULT),
        NOT_FOUND(
                new RequestNotFoundException("That's a RequestNotFoundException that should be handled by onNotFound"),
                new RequestNotFoundException("not important"),
                (ninja, context, e) -> ninja.getNotFoundResult(context, (RequestNotFoundException) e),
                Result.SC_404_NOT_FOUND,
                NinjaConstant.LOCATION_VIEW_HTML_NOT_FOUND_KEY,
                NinjaConstant.LOCATION_VIEW_FTL_HTML_NOT_FOUND,
                NinjaConstant.I18N_NINJA_SYSTEM_NOT_FOUND_TEXT_KEY,
                NinjaConstant.I18N_NINJA_SYSTEM_NOT_FOUND_TEXT_DEFAULT);

        interface ErrorResultMethod {
            Result call(NinjaDefault ninjaDefault, Context context, Exception exception);
        }

        final Exception exceptionOfTheRoute;
        final Exception exception;
        final ErrorResultMethod errorResultMethod;
        final int statusCode;
        final String viewKey;
        final String defaultView;
        final String textKey;
        final String defaultText;

        ErrorKind(Exception exceptionOfTheRoute, Exception exception, ErrorResultMethod errorResultMethod,
                int statusCode, String viewKey, String defaultView, String textKey, String defaultText) {
            this.exceptionOfTheRoute = exceptionOfTheRoute;
            this.exception = exception;
            this.errorResultMethod = errorResultMethod;
            this.statusCode = statusCode;
            this.viewKey = viewKey;
            this.defaultView = defaultView;
            this.textKey = textKey;
            this.defaultText = defaultText;
        }

        Result errorResult(NinjaDefault ninjaDefault, Context context, Exception exception) {
            return errorResultMethod.call(ninjaDefault, context, exception);
        }
    }

    @Nested
    class OnRouteRequest {
        @Test
        void handlesTheResultOfTheRoute() {
            when(routeRequestTo(route).next(contextImpl)).thenReturn(result);

            ninjaDefault.onRouteRequest(contextImpl);

            verify(contextImpl).setRoute(route);
            verify(resultHandler).handleResult(result, contextImpl);

            verify(ninjaDefault, never()).getInternalServerErrorResult(any(Context.class), any(Exception.class), any());
            verify(ninjaDefault, never()).getBadRequestResult(any(Context.class), any(BadRequestException.class));
            verify(ninjaDefault, never()).getForbiddenResult(any(Context.class), any(ForbiddenRequestException.class));
            verify(ninjaDefault, never()).getNotFoundResult(any(Context.class), any(RequestNotFoundException.class));
            verify(ninjaDefault, never()).getNotFoundResult(any(Context.class));
        }

        @Test
        void answersAnyOtherExceptionWithInternalServerError() {
            Exception exception = new RuntimeException("That's a very generic exception that should be handled by onError!");
            when(routeRequestTo(route).next(contextImpl)).thenThrow(exception);

            ninjaDefault.onRouteRequest(contextImpl);

            verify(ninjaDefault).getInternalServerErrorResult(contextImpl, exception, null);
        }

        @ParameterizedTest
        @EnumSource
        void answersWithTheErrorResultOfTheException(ErrorKind errorKind) {
            when(routeRequestTo(route).next(contextImpl)).thenThrow(errorKind.exceptionOfTheRoute);

            ninjaDefault.onRouteRequest(contextImpl);

            errorKind.errorResult(verify(ninjaDefault), contextImpl, errorKind.exceptionOfTheRoute);
        }

        @ParameterizedTest
        @EnumSource
        void rendersADiagnosticErrorInDiagnosticMode(ErrorKind errorKind) {
            when(routeRequestTo(route).next(contextImpl)).thenThrow(errorKind.exceptionOfTheRoute);
            enableDiagnostics();

            ninjaDefault.onRouteRequest(contextImpl);

            Result result = errorKind.errorResult(ninjaDefault, contextImpl, errorKind.exceptionOfTheRoute);
            assertThat(result.getRenderable(), instanceOf(DiagnosticError.class));
        }

        @Test
        void answersAnUnknownRouteWithNotFound() {
            when(router.getRouteFor(anyString(), anyString())).thenReturn(null);

            ninjaDefault.onRouteRequest(contextImpl);

            verify(ninjaDefault).getNotFoundResult(contextImpl);
        }

        @Test
        void rendersADiagnosticErrorForAnUnknownRouteInDiagnosticMode() {
            when(router.getRouteFor(anyString(), anyString())).thenReturn(null);
            enableDiagnostics();

            ninjaDefault.onRouteRequest(contextImpl);

            assertThat(ninjaDefault.getNotFoundResult(contextImpl).getRenderable(), instanceOf(DiagnosticError.class));
        }
    }

    @Nested
    class OnException {
        @ParameterizedTest
        @MethodSource
        void returnsTheErrorResultOfTheException(ErrorKind errorKind, Exception exception) {
            Result result = ninjaDefault.onException(contextImpl, exception);

            errorKind.errorResult(verify(ninjaDefault), contextImpl, exception);
            assertThat(result.getStatusCode(), is(errorKind.statusCode));
        }

        static Stream<Arguments> returnsTheErrorResultOfTheException() {
            return Stream.of(
                    arguments(ErrorKind.BAD_REQUEST, new BadRequestException()),
                    arguments(ErrorKind.FORBIDDEN, new ForbiddenRequestException()),
                    arguments(ErrorKind.NOT_FOUND, new RequestNotFoundException()));
        }

        @Test
        void returnsInternalServerErrorForAnyOtherException() {
            Exception anyException = new Exception();

            Result result = ninjaDefault.onException(contextImpl, anyException);

            verify(ninjaDefault).getInternalServerErrorResult(contextImpl, anyException, null);
            assertThat(result.getStatusCode(), is(Result.SC_500_INTERNAL_SERVER_ERROR));
        }
    }

    @Nested
    class ErrorResult {
        @ParameterizedTest
        @EnumSource
        void leavesTheContentTypeToContentNegotiation(ErrorKind errorKind) {
            Result result = errorKind.errorResult(ninjaDefault, contextImpl, errorKind.exception);

            assertThat(result.getContentType(), is(nullValue()));
            assertThat(result.supportedContentTypes(), hasSize(3));
        }

        @ParameterizedTest
        @EnumSource
        void fallsBackToHtml(ErrorKind errorKind) {
            Result result = errorKind.errorResult(ninjaDefault, contextImpl, errorKind.exception);

            assertThat(result.fallbackContentType().get(), is(Result.TEXT_HTML));
        }

        @ParameterizedTest
        @EnumSource
        void hasStatusTemplateAndMessage(ErrorKind errorKind) {
            when(ninjaProperties.getWithDefault(errorKind.viewKey, errorKind.defaultView)).thenReturn(errorKind.defaultView);

            Result result = errorKind.errorResult(ninjaDefault, contextImpl, errorKind.exception);

            assertThat(result.getStatusCode(), is(errorKind.statusCode));
            assertThat(result.getTemplate(), is(errorKind.defaultView));
            assertThat(result.getRenderable(), instanceOf(Message.class));

            verify(messages).getWithDefault(
                    eq(errorKind.textKey), eq(errorKind.defaultText), eq(contextImpl), any(Optional.class));
            verify(messages).get(eq(errorKind.exception.getMessage()), eq(contextImpl), any(Optional.class));
        }

        @Test
        void unknownRouteLeavesTheContentTypeToContentNegotiation() {
            Result result = ninjaDefault.getNotFoundResult(contextImpl);

            assertThat(result.getContentType(), is(nullValue()));
            assertThat(result.supportedContentTypes(), hasSize(3));
        }

        @Test
        void unknownRouteFallsBackToHtml() {
            Result result = ninjaDefault.getNotFoundResult(contextImpl);

            assertThat(result.fallbackContentType().get(), is(Result.TEXT_HTML));
        }

        @Test
        void unknownRouteHasStatusTemplateAndMessage() {
            when(ninjaProperties.getWithDefault(
                    NinjaConstant.LOCATION_VIEW_HTML_NOT_FOUND_KEY,
                    NinjaConstant.LOCATION_VIEW_FTL_HTML_NOT_FOUND))
                    .thenReturn(NinjaConstant.LOCATION_VIEW_FTL_HTML_NOT_FOUND);

            Result result = ninjaDefault.getNotFoundResult(contextImpl);

            assertThat(result.getStatusCode(), is(Result.SC_404_NOT_FOUND));
            assertThat(result.getTemplate(), is(NinjaConstant.LOCATION_VIEW_FTL_HTML_NOT_FOUND));
            assertThat(result.getRenderable(), instanceOf(Message.class));

            verify(messages).getWithDefault(
                    eq(NinjaConstant.I18N_NINJA_SYSTEM_NOT_FOUND_TEXT_KEY),
                    eq(NinjaConstant.I18N_NINJA_SYSTEM_NOT_FOUND_TEXT_DEFAULT),
                    eq(contextImpl),
                    any(Optional.class));
        }
    }

    @Test
    void frameworkStartStartsTheLifecycleService() {
        ninjaDefault.onFrameworkStart();

        verify(lifecycleService).start();
    }

    @Test
    void frameworkShutdownStopsTheLifecycleService() {
        ninjaDefault.onFrameworkShutdown();

        verify(lifecycleService).stop();
    }

    @Test
    void errorResultOfAnAsyncRequestIsReturnedAsync() {
        when(contextImpl.isAsync()).thenReturn(true);

        ninjaDefault.renderErrorResultAndCatchAndLogExceptions(result, contextImpl);

        verify(contextImpl).isAsync();
        verify(contextImpl).returnResultAsync(result);
    }

    @Test
    void errorResultOfASyncRequestIsHandledRightAway() {
        when(contextImpl.isAsync()).thenReturn(false);

        ninjaDefault.renderErrorResultAndCatchAndLogExceptions(result, contextImpl);

        verify(resultHandler).handleResult(result, contextImpl);
    }

    @ParameterizedTest
    @ValueSource(booleans = {true, false})
    void diagnosticsInDevModeDependOnTheProperty(boolean enabled) {
        when(ninjaProperties.getBooleanWithDefault(NinjaConstant.DIAGNOSTICS_KEY_NAME, true)).thenReturn(enabled);
        when(ninjaProperties.isDev()).thenReturn(true);

        assertThat(ninjaDefault.isDiagnosticsEnabled(), is(enabled));

        verify(ninjaProperties).isDev();
        verify(ninjaProperties).getBooleanWithDefault(NinjaConstant.DIAGNOSTICS_KEY_NAME, true);
    }

    @Test
    void diagnosticsAreDisabledOutsideDevMode() {
        when(ninjaProperties.isDev()).thenReturn(false);

        assertThat(ninjaDefault.isDiagnosticsEnabled(), is(false));

        verify(ninjaProperties).isDev();
        verify(ninjaProperties, never()).getBooleanWithDefault(NinjaConstant.DIAGNOSTICS_KEY_NAME, true);
    }

}
