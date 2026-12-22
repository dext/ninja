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

package controllers;

import com.neovisionaries.ws.client.OpeningHandshakeException;
import com.neovisionaries.ws.client.WebSocket;
import com.neovisionaries.ws.client.WebSocketAdapter;
import com.neovisionaries.ws.client.WebSocketCloseCode;
import com.neovisionaries.ws.client.WebSocketFactory;
import java.io.IOException;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import ninja.RecycledNinjaServerTester;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.hamcrest.CoreMatchers.is;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ChatWebSocketTest extends RecycledNinjaServerTester {
    private WebSocket ws;

    @BeforeEach
    void createSocket() throws IOException {
        ws = createSocket("/chat");
    }

    @AfterEach
    void disconnect() {
        ws.disconnect(WebSocketCloseCode.NORMAL);
    }

    private WebSocket createSocket(String path) throws IOException {
        return new WebSocketFactory().createSocket(withBaseUrl(path).replace("http://", "ws://"));
    }

    @Test
    void handshakeUnauthorized() throws IOException {
        WebSocket unauthorized = createSocket("/chat?status=401");
        try {
            OpeningHandshakeException e = assertThrows(OpeningHandshakeException.class, unauthorized::connect);
            assertThat(e.getStatusLine().getStatusCode(), is(401));
        } finally {
            unauthorized.disconnect(WebSocketCloseCode.NORMAL);
        }
    }

    @Test
    void sendAndReceiveText() throws Exception {
        String chatId = UUID.randomUUID().toString();
        ws.addHeader("X-Chat-Id", chatId);
        ws.connect();
        BlockingQueue<String> received = new LinkedBlockingQueue<>();
        ws.addListener(new WebSocketAdapter() {
            @Override
            public void onTextMessage(WebSocket websocket, String text) throws Exception {
                received.put(text);
            }
        });

        ws.sendText("chat-id");

        assertThat(received.poll(2L, TimeUnit.SECONDS), is(chatId));
    }

    @Test
    void sendAndReceiveBinary() throws Exception {
        String chatId = UUID.randomUUID().toString();
        ws.addHeader("X-Chat-Id", chatId);
        ws.connect();
        BlockingQueue<byte[]> received = new LinkedBlockingQueue<>();
        ws.addListener(new WebSocketAdapter() {
            @Override
            public void onBinaryMessage(WebSocket websocket, byte[] binary) throws Exception {
                received.put(binary);
            }
        });

        ws.sendText("binary1");

        assertThat(received.poll(2L, TimeUnit.SECONDS), is(ChatWebSocket.BINARY1));
    }

    @ParameterizedTest
    @CsvSource({"chat, chat", "chat2,"})
    void agreesOnASupportedProtocolOnly(String requestedProtocol, String agreedProtocol) throws Exception {
        ws.addProtocol(requestedProtocol);
        ws.connect();

        assertThat(ws.getAgreedProtocol(), is(agreedProtocol));
    }

}
