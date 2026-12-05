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

import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.CoreMatchers.nullValue;
import static org.junit.Assert.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.databind.ObjectMapper;
import ninja.exceptions.BadRequestException;
import ninja.exceptions.ForbiddenRequestException;
import ninja.exceptions.RequestNotFoundException;
import ninja.i18n.LangImpl;
import ninja.i18n.MessagesImpl;
import ninja.utils.Message;
import ninja.utils.NinjaConstant;
import ninja.utils.NinjaProperties;
import ninja.utils.ResultHandler;
import org.junit.Before;
import org.junit.Test;
import org.mockito.ArgumentCaptor;

/**
 * Checks what text from an exception ends up in the {@link Message} that
 * {@link NinjaDefault} renders as the HTML, JSON or XML error body. Uses the real
 * {@link MessagesImpl}, because the formatting of exception text happens there.
 */
public class NinjaDefaultErrorMessageTest {
    private static final String INTERNAL_DETAIL =
            "Connection to db.internal.example:5432 refused for user app_rw";
    private static final String INTERNAL_SERVER_ERROR_TEXT = "Oops. That's an internal server error and all we know.";

    private NinjaProperties ninjaProperties;
    private Context.Impl context;
    private Route route;
    private ResultHandler resultHandler;
    private NinjaDefault ninjaDefault;

    @Before
    public void before() {
        ninjaProperties = mock(NinjaProperties.class);
        context = mock(Context.Impl.class);
        route = mock(Route.class);
        resultHandler = mock(ResultHandler.class);

        when(context.getMethod()).thenReturn("GET");
        when(context.getRequestPath()).thenReturn("/path");
        when(context.getRoute()).thenReturn(route);
        when(ninjaProperties.getStringArray(NinjaConstant.applicationLanguages)).thenReturn(new String[] {"en"});

        ninjaDefault = new NinjaDefault();
        ninjaDefault.ninjaProperties = ninjaProperties;
        ninjaDefault.messages = new MessagesImpl(ninjaProperties, new LangImpl(ninjaProperties));
        ninjaDefault.resultHandler = resultHandler;
    }

    @Test
    public void prodInternalServerErrorJsonDoesNotContainExceptionMessage() throws Exception {
        when(ninjaProperties.isProd()).thenReturn(true);

        Result result = ninjaDefault.getInternalServerErrorResult(
                context, new RuntimeException(INTERNAL_DETAIL), null);

        // Mappers that drop null fields are common, and API clients look for the "error" key.
        ObjectMapper objectMapper = new ObjectMapper().setSerializationInclusion(JsonInclude.Include.NON_NULL);
        String json = objectMapper.writeValueAsString(result.getRenderable());
        assertThat(json, equalTo("{\"text\":\"" + INTERNAL_SERVER_ERROR_TEXT
                + "\",\"error\":\"" + INTERNAL_SERVER_ERROR_TEXT + "\"}"));
    }

    @Test
    public void prodInternalServerErrorHidesExceptionMessageEvenWhenClientErrorMessagesAreShown() {
        when(ninjaProperties.isProd()).thenReturn(true);
        when(ninjaProperties.getBooleanWithDefault(NinjaConstant.NINJA_ERRORS_SHOW_CLIENT_ERROR_MESSAGES, false))
                .thenReturn(true);

        Result result = ninjaDefault.getInternalServerErrorResult(
                context, new RuntimeException(INTERNAL_DETAIL), null);

        assertThat(message(result).error, equalTo(INTERNAL_SERVER_ERROR_TEXT));
    }

    @Test
    public void prodClientErrorsDoNotContainExceptionMessageByDefault() {
        when(ninjaProperties.isProd()).thenReturn(true);

        Result badRequest = ninjaDefault.getBadRequestResult(context, new BadRequestException(INTERNAL_DETAIL));
        Result forbidden = ninjaDefault.getForbiddenResult(context, new ForbiddenRequestException(INTERNAL_DETAIL));
        Result notFound = ninjaDefault.getNotFoundResult(context, new RequestNotFoundException(INTERNAL_DETAIL));

        assertThat(message(badRequest).error, equalTo("Oops. That's a bad request and all we know."));
        assertThat(message(forbidden).error, equalTo("Oops. That's forbidden and all we know."));
        assertThat(message(notFound).error, equalTo("Oops. The requested route cannot be found."));
    }

    @Test
    public void prodClientErrorsContainExceptionMessageWhenEnabled() {
        when(ninjaProperties.isProd()).thenReturn(true);
        when(ninjaProperties.getBooleanWithDefault(NinjaConstant.NINJA_ERRORS_SHOW_CLIENT_ERROR_MESSAGES, false))
                .thenReturn(true);

        Result badRequest = ninjaDefault.getBadRequestResult(context, new BadRequestException("code is required"));
        Result forbidden = ninjaDefault.getForbiddenResult(context, new ForbiddenRequestException("Not your team"));
        Result notFound = ninjaDefault.getNotFoundResult(context, new RequestNotFoundException("No such invoice"));

        assertThat(message(badRequest).error, equalTo("code is required"));
        assertThat(message(forbidden).error, equalTo("Not your team"));
        assertThat(message(notFound).error, equalTo("No such invoice"));
    }

    @Test
    public void exceptionMessageWithBracesAndQuotesIsShownVerbatimOutsideProd() {
        String text = "Unexpected token {name} in 'payload' at {0";

        Result result = ninjaDefault.getInternalServerErrorResult(context, new RuntimeException(text), null);

        assertThat(message(result).error, equalTo(text));
    }

    @Test
    public void exceptionMessageWithBracesStillProducesTheErrorResult() {
        Router router = mock(Router.class);
        when(router.getRouteFor("GET", "/path")).thenReturn(route);
        ninjaDefault.router = router;
        FilterChain filterChain = mock(FilterChain.class);
        when(route.getFilterChain()).thenReturn(filterChain);
        when(filterChain.next(context)).thenThrow(new RuntimeException("Unmatched { brace"));

        ninjaDefault.onRouteRequest(context);

        ArgumentCaptor<Result> resultCaptor = ArgumentCaptor.forClass(Result.class);
        verify(resultHandler).handleResult(resultCaptor.capture(), eq(context));
        assertThat(resultCaptor.getValue().getStatusCode(), equalTo(Result.SC_500_INTERNAL_SERVER_ERROR));
        assertThat(message(resultCaptor.getValue()).error, equalTo("Unmatched { brace"));
    }

    @Test
    public void exceptionMessageThatIsAnI18nKeyIsTranslatedOutsideProd() {
        Result result = ninjaDefault.getBadRequestResult(context, new BadRequestException("language"));

        assertThat(message(result).error, equalTo("defaultlanguage"));
    }

    @Test
    public void exceptionWithoutMessageGivesNoErrorText() {
        Result result = ninjaDefault.getInternalServerErrorResult(context, new NullPointerException(), null);

        assertThat(message(result).error, nullValue());
    }

    private static Message message(Result result) {
        return (Message) result.getRenderable();
    }

}
