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

import java.util.List;
import javax.mail.internet.InternetAddress;
import ninja.postoffice.Mail;
import ninja.postoffice.common.MailImpl;
import ninja.postoffice.common.MailImplTestHelper;
import ninja.postoffice.common.Tuple;
import org.apache.commons.mail.MultiPartEmail;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.hasItems;
import static org.hamcrest.Matchers.instanceOf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CommonsMailHelperImplTest {
    private final CommonsmailHelper commonsmailHelper = new CommonsmailHelperImpl();

    @ParameterizedTest(name = "text {0}, html {1}")
    @CsvSource(delimiter = '|', textBlock = """
            simple body text |                          | org.apache.commons.mail.MultiPartEmail
                             | <br>simple body text<br> | org.apache.commons.mail.HtmlEmail
            simple body text | <br>simple body text<br> | org.apache.commons.mail.HtmlEmail
            """)
    void bodyDecidesTheKindOfEmail(String text, String html, Class<?> expectedType) throws Exception {
        Mail mail = new MailImpl();
        if (text != null) {
            mail.setBodyText(text);
        }
        if (html != null) {
            mail.setBodyHtml(html);
        }

        assertThat(commonsmailHelper.createMultiPartEmailWithContent(mail), instanceOf(expectedType));
    }

    // The header parameters are not tested, as we cannot get back the headers set easily.
    @Test
    void doPopulateMultipartMailWithContent() throws Exception {
        Mail mail = MailImplTestHelper.getMailImplWithDemoContent();
        MultiPartEmail email = commonsmailHelper.createMultiPartEmailWithContent(mail);

        commonsmailHelper.doPopulateMultipartMailWithContent(email, mail);

        assertEquals("subject", email.getSubject());
        assertEquals(new InternetAddress("from1@domain"), email.getFromAddress());
        assertAddresses(email.getReplyToAddresses(), "replyTo1@domain", "replyTo2@domain");
        assertAddresses(email.getToAddresses(), "to1@domain", "to2@domain");
        assertAddresses(email.getCcAddresses(), "cc1@domain", "cc2@domain");
        assertAddresses(email.getBccAddresses(), "bcc1@domain", "bcc2@domain");
    }

    private static void assertAddresses(List<InternetAddress> addresses, String first, String second) throws Exception {
        assertThat(addresses, hasItems(new InternetAddress(first), new InternetAddress(second)));
    }

    @Test
    void doSetServerParameter() throws Exception {
        MultiPartEmail email = emailWithServerParameters(false);

        assertEquals("33", email.getSmtpPort());
        assertEquals("mail.superserver.com", email.getHostName());
        assertTrue(email.getMailSession().getDebug());
    }

    @Test
    void doSetServerParameterStartTlsEnabled() throws Exception {
        MultiPartEmail email = emailWithServerParameters(true);

        assertTrue(email.isStartTLSEnabled());
        assertTrue(email.isStartTLSRequired());
    }

    private MultiPartEmail emailWithServerParameters(boolean startTls) throws Exception {
        MultiPartEmail email =
                commonsmailHelper.createMultiPartEmailWithContent(MailImplTestHelper.getMailImplWithDemoContent());
        commonsmailHelper.doSetServerParameter(email, "mail.superserver.com", 33, true, startTls, startTls,
                "username", "password", true);
        return email;
    }

    @Test
    void createListOfAddresses() throws Exception {
        List<Tuple<String, String>> addresses =
                commonsmailHelper.createListOfAddresses(List.of("The user <the.user@me.com>", "another.user@me.com"));

        assertEquals(2, addresses.size());
        assertEquals("the.user@me.com", addresses.get(0).x);
        assertEquals("The user", addresses.get(0).y);
        assertEquals("another.user@me.com", addresses.get(1).x);
        assertNull(addresses.get(1).y);
    }

    @ParameterizedTest
    @CsvSource({"The user <the.user@me.com>, the.user@me.com, The user", "email@me.com, email@me.com,"})
    void createValidEmailFromString(String text, String expectedAddress, String expectedName) throws Exception {
        Tuple<String, String> address = commonsmailHelper.createValidEmailFromString(text);

        assertEquals(expectedAddress, address.x);
        assertEquals(expectedName, address.y);
    }
}
