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

import static org.hamcrest.CoreMatchers.containsString;
import static org.junit.Assert.assertThat;
import static org.junit.Assert.assertThrows;

import ninja.postoffice.PostofficeConstant;
import ninja.utils.NinjaMode;
import ninja.utils.NinjaPropertiesImpl;

import org.junit.Test;

public class PostofficeCommonsmailImplTest {
    @Test
    public void prodRefusesCredentialsWithoutTls() {
        NinjaPropertiesImpl props = smtpPropertiesWithCredentials(NinjaMode.prod);

        IllegalStateException e = assertThrows(IllegalStateException.class, () -> create(props));

        assertThat(e.getMessage(), containsString(PostofficeConstant.smtpPlaintextAuthAllowed));
    }

    @Test
    public void prodRefusesCredentialsWhenStartTlsIsOptional() {
        NinjaPropertiesImpl props = smtpPropertiesWithCredentials(NinjaMode.prod);
        props.setProperty(PostofficeConstant.smtpStartTLS, "true");

        assertThrows(IllegalStateException.class, () -> create(props));
    }

    @Test
    public void prodAcceptsCredentialsWhenStartTlsIsRequired() {
        NinjaPropertiesImpl props = smtpPropertiesWithCredentials(NinjaMode.prod);
        props.setProperty(PostofficeConstant.smtpStartTLS, "true");
        props.setProperty(PostofficeConstant.smtpStartTLSRequired, "true");

        create(props);
    }

    @Test
    public void prodAcceptsCredentialsOverImplicitTls() {
        NinjaPropertiesImpl props = smtpPropertiesWithCredentials(NinjaMode.prod);
        props.setProperty(PostofficeConstant.smtpSsl, "true");

        create(props);
    }

    @Test
    public void prodAcceptsPlaintextCredentialsWhenAllowed() {
        NinjaPropertiesImpl props = smtpPropertiesWithCredentials(NinjaMode.prod);
        props.setProperty(PostofficeConstant.smtpPlaintextAuthAllowed, "true");

        create(props);
    }

    @Test
    public void prodAcceptsPlaintextWithoutCredentials() {
        NinjaPropertiesImpl props = NinjaPropertiesImpl.builder().withMode(NinjaMode.prod).build();
        props.setProperty(PostofficeConstant.smtpHost, "localhost");

        create(props);
    }

    @Test
    public void devAcceptsPlaintextCredentials() {
        create(smtpPropertiesWithCredentials(NinjaMode.dev));
    }

    private static NinjaPropertiesImpl smtpPropertiesWithCredentials(NinjaMode mode) {
        NinjaPropertiesImpl props = NinjaPropertiesImpl.builder().withMode(mode).build();
        props.setProperty(PostofficeConstant.smtpHost, "smtp.example.com");
        props.setProperty(PostofficeConstant.smtpUser, "user");
        props.setProperty(PostofficeConstant.smtpPassword, "secret");
        return props;
    }

    private static PostofficeCommonsmailImpl create(NinjaPropertiesImpl props) {
        return new PostofficeCommonsmailImpl(new CommonsmailHelperImpl(), props);
    }

}
