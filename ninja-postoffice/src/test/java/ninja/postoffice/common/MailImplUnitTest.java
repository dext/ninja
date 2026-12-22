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

package ninja.postoffice.common;

import ninja.postoffice.Mail;
import org.junit.jupiter.api.Test;

import static org.hamcrest.MatcherAssert.assertThat;
import static org.hamcrest.Matchers.hasItems;
import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;

class MailImplUnitTest {
    @Test
    void keepsEverythingThatWasSet() {
        Mail mail = MailImplTestHelper.getMailImplWithDemoContent();
        mail.setCharset("utf-8");

        assertAll(
                () -> assertEquals("subject", mail.getSubject()),
                () -> assertEquals("from1@domain", mail.getFrom()),
                () -> assertThat(mail.getReplyTo(), hasItems("replyTo1@domain", "replyTo2@domain")),
                () -> assertEquals("utf-8", mail.getCharset()),
                () -> assertEquals("value1", mail.getHeaders().get("header1")),
                () -> assertEquals("value2", mail.getHeaders().get("header2")),
                () -> assertThat(mail.getTos(), hasItems("to1@domain", "to2@domain")),
                () -> assertThat(mail.getCcs(), hasItems("cc1@domain", "cc2@domain")),
                () -> assertThat(mail.getBccs(), hasItems("bcc1@domain", "bcc2@domain")),
                () -> assertEquals("bodyText", mail.getBodyText()),
                () -> assertEquals("bodyHtml", mail.getBodyHtml()));
    }
}
