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

package ninja.postoffice.mock;

import ninja.postoffice.Mail;
import ninja.postoffice.common.MailImpl;
import org.junit.jupiter.api.Test;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class PostofficeMockImplTest {
    private final PostofficeMockImpl postoffice = new PostofficeMockImpl();

    @Test
    void keepsTheLastSentMail() throws Exception {
        assertNull(postoffice.getLastSentMail());

        postoffice.send(mail("first mail"));
        assertLastSentMail("first mail");

        postoffice.send(mail("second mail"));
        assertLastSentMail("second mail");
    }

    private static Mail mail(String subject) {
        Mail mail = new MailImpl();
        mail.setSubject(subject);
        mail.addTo("to@localhost");
        mail.setFrom("from@localhost");
        mail.setBodyText("simple body text");
        return mail;
    }

    private void assertLastSentMail(String expectedSubject) {
        Mail mail = postoffice.getLastSentMail();
        assertAll(
                () -> assertEquals(expectedSubject, mail.getSubject()),
                () -> assertThat(mail.getTos(), hasItem("to@localhost")),
                () -> assertEquals("from@localhost", mail.getFrom()),
                () -> assertEquals("simple body text", mail.getBodyText()));
    }
}
