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

import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CryptoTest {
    @Mock
    private NinjaProperties ninjaProperties;

    @ParameterizedTest
    @CsvSource(textBlock = """
            f0f591a35650937c9559ee8f98cc29dac46c3fcb, Sentence to sign
            ba864c24a2a80a639d4f76bb44fd71650dcd4904, Another sentence to sign
            4ad5fb0895dbc0c7172f9fc85d59f74b69f99b8b, Yet another sentence to sign
            """)
    void signsWithTheApplicationSecret(String expectedSignature, String text) {
        when(ninjaProperties.getOrDie(NinjaConstant.applicationSecret))
                .thenReturn("Fxu6U5BTGIJZ06c8bD1xkhHc3Ct5JZXlst8tJ1K5uJJPaLdceDo6CUz0iWpjjQUY");

        assertEquals(expectedSignature, new Crypto(ninjaProperties).signHmacSha1(text));
    }
}
