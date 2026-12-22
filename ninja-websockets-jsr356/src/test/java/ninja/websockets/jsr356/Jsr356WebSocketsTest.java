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

package ninja.websockets.jsr356;

import ninja.Route;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.websocket.DeploymentException;
import javax.websocket.Endpoint;
import javax.websocket.server.ServerContainer;
import javax.websocket.server.ServerEndpointConfig;

import static org.hamcrest.CoreMatchers.is;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class Jsr356WebSocketsTest {
    private final ServerContainer serverContainer = mock(ServerContainer.class);
    private final Route route = mock(Route.class);
    private final Jsr356WebSockets webSockets = new Jsr356WebSockets(serverContainer);

    @BeforeEach
    void setUp() {
        when(route.getUri()).thenReturn("/test");
    }

    @Test
    void compileRouteAddsTheEndpoint() throws DeploymentException {
        doReturn(Endpoint.class).when(route).getControllerClass();

        assertTrue(webSockets.isEnabled());
        webSockets.compileRoute(route);

        verify(serverContainer).addEndpoint(any(ServerEndpointConfig.class));
    }

    @Test
    void compileRouteRefusesAControllerThatIsNotAnEndpoint() throws DeploymentException {
        doReturn(Object.class).when(route).getControllerClass();

        assertTrue(webSockets.isEnabled());
        assertThrows(IllegalArgumentException.class, () -> webSockets.compileRoute(route));

        verify(serverContainer, never()).addEndpoint(any(ServerEndpointConfig.class));
    }
}
