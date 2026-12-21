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

import javax.net.ssl.SSLContext;
import ninja.postoffice.Mail;
import ninja.postoffice.PostofficeConstant;
import ninja.postoffice.common.MailImplTestHelper;
import ninja.utils.NinjaMode;
import ninja.utils.NinjaPropertiesImpl;
import org.apache.commons.mail.EmailException;
import org.apache.commons.mail.MultiPartEmail;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.hamcrest.CoreMatchers.containsString;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The client trusts the server certificate in every test here, the way it trusts any certificate
 * from a public CA. Only the name on the certificate decides whether the mail may go out.
 */
class CommonsMailHelperImplServerIdentityTest {
    private static final String ATTACKER_KEYSTORE = "attacker-example.p12";
    private static final String LOCALHOST_KEYSTORE = "localhost.p12";

    private final CommonsmailHelper commonsmailHelper = new CommonsmailHelperImpl();

    private SSLContext originalDefaultContext;

    @BeforeEach
    void rememberDefaultSslContext() throws Exception {
        originalDefaultContext = SSLContext.getDefault();
    }

    @AfterEach
    void restoreDefaultSslContext() {
        SSLContext.setDefault(originalDefaultContext);
    }

    @ParameterizedTest(name = "{0}: ssl {1}, startTls {2}, startTlsRequired {3}")
    @CsvSource({"IMPLICIT_TLS, true, false, false", "STARTTLS, false, true, true", "STARTTLS, false, false, true"})
    void rejectsACertificateForAnotherHost(TlsSmtpServer.Mode mode, boolean ssl, boolean startTls, boolean startTlsRequired)
            throws Exception {
        try (TlsSmtpServer server = startServerTrustedByClient(ATTACKER_KEYSTORE, mode)) {
            MultiPartEmail email = emailTo(server, ssl, startTls, startTlsRequired);

            assertIdentityRejected(assertThrows(EmailException.class, email::send));
            assertFalse(server.authReceived(), "credentials were sent to a server with a certificate for another host");
            assertFalse(server.messageReceived());
        }
    }

    @ParameterizedTest(name = "{0}: ssl {1}, startTls {2}, startTlsRequired {3}")
    @CsvSource({"IMPLICIT_TLS, true, false, false", "STARTTLS, false, true, true"})
    void acceptsACertificateForTheConfiguredHost(TlsSmtpServer.Mode mode, boolean ssl, boolean startTls,
            boolean startTlsRequired) throws Exception {
        try (TlsSmtpServer server = startServerTrustedByClient(LOCALHOST_KEYSTORE, mode)) {
            emailTo(server, ssl, startTls, startTlsRequired).send();

            assertTrue(server.authReceived());
            assertTrue(server.messageReceived());
        }
    }

    @Test
    void postofficeRejectsCertificateForAnotherHostByDefault() throws Exception {
        try (TlsSmtpServer server = startServerTrustedByClient(ATTACKER_KEYSTORE, TlsSmtpServer.Mode.STARTTLS)) {
            PostofficeCommonsmailImpl postoffice = postofficeFor(server, null);

            assertIdentityRejected(assertThrows(EmailException.class,
                    () -> postoffice.send(MailImplTestHelper.getMailImplWithDemoContent())));
            assertFalse(server.authReceived());
        }
    }

    @Test
    void postofficeSkipsIdentityCheckWhenConfigured() throws Exception {
        try (TlsSmtpServer server = startServerTrustedByClient(ATTACKER_KEYSTORE, TlsSmtpServer.Mode.STARTTLS)) {
            postofficeFor(server, "false").send(MailImplTestHelper.getMailImplWithDemoContent());

            assertTrue(server.messageReceived());
        }
    }

    private static void assertIdentityRejected(EmailException e) {
        Throwable cause = e;
        while (cause.getCause() != null) {
            cause = cause.getCause();
        }
        assertThat(cause.getMessage(), containsString("Can't verify identity of server: localhost"));
    }

    private static PostofficeCommonsmailImpl postofficeFor(TlsSmtpServer server, String checkServerIdentity) {
        NinjaPropertiesImpl props = NinjaPropertiesImpl.builder().withMode(NinjaMode.prod).build();
        props.setProperty(PostofficeConstant.smtpHost, "localhost");
        props.setProperty(PostofficeConstant.smtpPort, String.valueOf(server.getPort()));
        props.setProperty(PostofficeConstant.smtpStartTLS, "true");
        props.setProperty(PostofficeConstant.smtpStartTLSRequired, "true");
        props.setProperty(PostofficeConstant.smtpUser, "user");
        props.setProperty(PostofficeConstant.smtpPassword, "secret");
        if (checkServerIdentity != null) {
            props.setProperty(PostofficeConstant.smtpSslCheckServerIdentity, checkServerIdentity);
        }
        return new PostofficeCommonsmailImpl(new CommonsmailHelperImpl(), props);
    }

    private static TlsSmtpServer startServerTrustedByClient(String keystore, TlsSmtpServer.Mode mode) throws Exception {
        SSLContext.setDefault(TlsSmtpServer.clientContextTrusting(keystore));
        return new TlsSmtpServer(keystore, mode);
    }

    private MultiPartEmail emailTo(TlsSmtpServer server, boolean ssl, boolean startTls, boolean startTlsRequired)
            throws Exception {
        Mail mail = MailImplTestHelper.getMailImplWithDemoContent();
        MultiPartEmail email = commonsmailHelper.createMultiPartEmailWithContent(mail);
        commonsmailHelper.doPopulateMultipartMailWithContent(email, mail);
        commonsmailHelper.doSetServerParameter(email, "localhost", server.getPort(), ssl, startTls,
                startTlsRequired, "user", "secret", false);
        // commons-email connects implicit TLS to its own SSL port, 465 unless told otherwise
        email.setSslSmtpPort(String.valueOf(server.getPort()));
        email.setSocketConnectionTimeout(5000);
        email.setSocketTimeout(5000);
        return email;
    }
}
