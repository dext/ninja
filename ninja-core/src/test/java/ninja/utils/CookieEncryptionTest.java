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

package ninja.utils;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.hamcrest.CoreMatchers.equalTo;
import static org.hamcrest.CoreMatchers.not;
import static org.hamcrest.MatcherAssert.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CookieEncryptionTest {
    @Mock
    NinjaProperties ninjaProperties;

    @Test
    void encryptionAndDecryptionWorksWhenEnabled() {
        String applicationSecret = SecretGenerator.generateSecret();
        when(ninjaProperties.getOrDie(NinjaConstant.applicationSecret))
               .thenReturn(applicationSecret);
        when(ninjaProperties.getBooleanWithDefault(NinjaConstant.applicationCookieEncrypted, false))
               .thenReturn(true);
        CookieEncryption cookieEncryption = new CookieEncryption(ninjaProperties);

        String stringToEncrypt = "a_very_big_secret";
        String encrypted = cookieEncryption.encrypt(stringToEncrypt);
        assertThat(encrypted, not(equalTo(stringToEncrypt)));

        String decrypted = cookieEncryption.decrypt(encrypted);
        assertThat(decrypted, equalTo(stringToEncrypt));
    }

    @Test
    void encryptionDoesNotDoAnythingWhenDisabled() {
        when(ninjaProperties.getBooleanWithDefault(NinjaConstant.applicationCookieEncrypted, false))
               .thenReturn(false);

        CookieEncryption cookieEncryption = new CookieEncryption(ninjaProperties);

        String stringToEncrypt = "a_very_big_secret";
        String encrypted = cookieEncryption.encrypt(stringToEncrypt);
        assertThat(encrypted, equalTo(stringToEncrypt));

        String decrypted = cookieEncryption.decrypt(encrypted);
        assertThat(decrypted, equalTo(stringToEncrypt));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "1234"})
    void encryptionFailsWhenSecretIsTooShort(String applicationSecret) {
        when(ninjaProperties.getOrDie(NinjaConstant.applicationSecret))
               .thenReturn(applicationSecret);
        when(ninjaProperties.getBooleanWithDefault(NinjaConstant.applicationCookieEncrypted, false))
               .thenReturn(true);

        assertThrows(RuntimeException.class, () -> new CookieEncryption(ninjaProperties));
    }

}
