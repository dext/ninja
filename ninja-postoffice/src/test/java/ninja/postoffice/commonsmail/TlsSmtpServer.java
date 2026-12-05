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

package ninja.postoffice.commonsmail;

import java.io.BufferedReader;
import java.io.Closeable;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.security.cert.Certificate;
import java.util.concurrent.atomic.AtomicBoolean;

import javax.net.ssl.KeyManagerFactory;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.TrustManagerFactory;

/**
 * A single-connection SMTP server that speaks TLS with the certificate from a test keystore.
 * It records whether the client got as far as sending AUTH or a message.
 */
class TlsSmtpServer implements Closeable {
    enum Mode { IMPLICIT_TLS, STARTTLS }

    private static final char[] PASSWORD = "changeit".toCharArray();

    private final Mode mode;
    private final SSLContext serverContext;
    private final ServerSocket serverSocket;
    private final Thread thread;
    private final AtomicBoolean authReceived = new AtomicBoolean();
    private final AtomicBoolean messageReceived = new AtomicBoolean();

    TlsSmtpServer(String keystoreResource, Mode mode) throws Exception {
        this.mode = mode;
        KeyStore keyStore = loadKeyStore(keystoreResource);
        KeyManagerFactory kmf = KeyManagerFactory.getInstance(KeyManagerFactory.getDefaultAlgorithm());
        kmf.init(keyStore, PASSWORD);
        serverContext = SSLContext.getInstance("TLS");
        serverContext.init(kmf.getKeyManagers(), null, null);

        // JavaMail connects to the first address "localhost" resolves to, which may be ::1
        InetAddress localhost = InetAddress.getByName("localhost");
        serverSocket = mode == Mode.IMPLICIT_TLS
                ? serverContext.getServerSocketFactory().createServerSocket(0, 1, localhost)
                : new ServerSocket(0, 1, localhost);

        thread = new Thread(this::serve, "tls-smtp-server");
        thread.setDaemon(true);
        thread.start();
    }

    /**
     * An SSL context that trusts only the certificate in the given keystore, as if a public CA had
     * issued it.
     */
    static SSLContext clientContextTrusting(String keystoreResource) throws Exception {
        Certificate certificate = loadKeyStore(keystoreResource).getCertificate("server");
        KeyStore trustStore = KeyStore.getInstance("PKCS12");
        trustStore.load(null, null);
        trustStore.setCertificateEntry("server", certificate);
        TrustManagerFactory tmf = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        tmf.init(trustStore);
        SSLContext context = SSLContext.getInstance("TLS");
        context.init(null, tmf.getTrustManagers(), null);
        return context;
    }

    int getPort() {
        return serverSocket.getLocalPort();
    }

    boolean authReceived() {
        return authReceived.get();
    }

    boolean messageReceived() {
        return messageReceived.get();
    }

    @Override
    public void close() throws IOException {
        serverSocket.close();
        try {
            thread.join(5000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static KeyStore loadKeyStore(String resource) throws Exception {
        KeyStore keyStore = KeyStore.getInstance("PKCS12");
        try (InputStream in = TlsSmtpServer.class.getResourceAsStream(resource)) {
            if (in == null) {
                throw new IllegalArgumentException("Missing test keystore " + resource);
            }
            keyStore.load(in, PASSWORD);
        }
        return keyStore;
    }

    private void serve() {
        try (Socket socket = serverSocket.accept()) {
            converse(socket);
        } catch (IOException e) {
            // the client hangs up once it rejects the certificate
        }
    }

    private void converse(Socket plainSocket) throws IOException {
        Socket socket = plainSocket;
        boolean tls = mode == Mode.IMPLICIT_TLS;
        BufferedReader in = reader(socket);
        OutputStream out = socket.getOutputStream();
        reply(out, "220 localhost ESMTP");
        String line;
        while ((line = in.readLine()) != null) {
            String command = line.toUpperCase();
            if (command.startsWith("EHLO")) {
                reply(out, tls ? "250-localhost\r\n250 AUTH PLAIN" : "250-localhost\r\n250 STARTTLS");
            } else if (command.startsWith("STARTTLS")) {
                reply(out, "220 Ready to start TLS");
                SSLSocket sslSocket = (SSLSocket) serverContext.getSocketFactory()
                        .createSocket(socket, null, socket.getPort(), true);
                sslSocket.setUseClientMode(false);
                sslSocket.startHandshake();
                socket = sslSocket;
                tls = true;
                in = reader(socket);
                out = socket.getOutputStream();
            } else if (command.startsWith("AUTH")) {
                authReceived.set(true);
                if (line.trim().split(" ").length < 3) {
                    reply(out, "334 ");
                    in.readLine();
                }
                reply(out, "235 Authenticated");
            } else if (command.startsWith("DATA")) {
                reply(out, "354 Go ahead");
                while ((line = in.readLine()) != null && !line.equals(".")) {
                    // discard the message body
                }
                messageReceived.set(true);
                reply(out, "250 Queued");
            } else if (command.startsWith("QUIT")) {
                reply(out, "221 Bye");
                return;
            } else {
                reply(out, "250 OK");
            }
        }
    }

    private static BufferedReader reader(Socket socket) throws IOException {
        return new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII));
    }

    private static void reply(OutputStream out, String reply) throws IOException {
        out.write((reply + "\r\n").getBytes(StandardCharsets.US_ASCII));
        out.flush();
    }

}
