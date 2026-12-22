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

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import static ninja.utils.CookieDataCodec.decode;
import static ninja.utils.CookieDataCodec.encode;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Named.named;

/**
 * CookieDataCodec and CookieDataCodecTest are imported from Play Framework.
 *
 * Enables us to use the same sessions as Play Framework if
 * the secret is the same.
 *
 * Also really important because we want to make sure that our client
 * side session mechanism is widely used and stable.
 * We don't want to reinvent
 * the wheel of securely encoding / decoding and signing cookie data.
 *
 * All praise goes to Play Framework and their awesome work.
 *
 */
class CookieDataCodecTest {
    @ParameterizedTest
    @MethodSource
    void decodesWhatItEncoded(Map<String, String> data) throws UnsupportedEncodingException {
        assertEquals(data, decoded(encode(data)));
    }

    static Stream<Named<Map<String, String>>> decodesWhatItEncoded() {
        return Stream.of(
                named("one key", Map.of("a", "b")),
                named("two keys", Map.of("a", "b", "c", "d")),
                named("empty value", Map.of("a", "")),
                named("null character", Map.of("a", "\u0000")),
                named("empty map", Map.of()),
                named("value that looks like another key", Map.of("a", "b&c=d")));
    }

    @ParameterizedTest(name = "character {0}")
    @MethodSource("controlCharacters")
    void encodesControlCharacters(int character) throws UnsupportedEncodingException {
        String value = Arrays.toString(Character.toChars(character));

        String data = encode(Map.of("a", value));

        assertFalse(data.contains(value));
        assertEquals(Map.of("a", value), decoded(data));
    }

    static IntStream controlCharacters() {
        return IntStream.range(0, 32);
    }

    @ParameterizedTest(name = "[{0}]")
    @ValueSource(strings = {" ", "\"", ",", ";", "\\"})
    void encodesCharactersThatAreSpecialInCookies(String special) throws UnsupportedEncodingException {
        Map<String, String> allSpecials = Map.of("a", " \",;\\");

        String data = encode(allSpecials);

        assertFalse(data.contains(special));
        assertEquals(allSpecials, decoded(data));
    }

    @ParameterizedTest
    @MethodSource
    void ignoresDataItCannotDecode(String data) throws UnsupportedEncodingException {
        assertEquals(Map.of(), decoded(data));
    }

    static Stream<Named<String>> ignoresDataItCannotDecode() {
        return Stream.of(
                named("previously supported format", oldEncoder(Map.of("a", "b", "c", "d"))),
                named("previously supported format with the new delimiters", oldEncoder(Map.of("a", "b&="))),
                named("gibberish", "asfjdlkasjdflk"));
    }

    private static Map<String, String> decoded(String data) throws UnsupportedEncodingException {
        Map<String, String> decoded = new HashMap<>();
        decode(decoded, data);
        return decoded;
    }

    private static String oldEncoder(Map<String, String> values) {
        StringBuilder flash = new StringBuilder();
        values.forEach((key, value) -> flash.append("\u0000").append(key).append(":").append(value).append("\u0000"));
        return URLEncoder.encode(flash.toString(), StandardCharsets.UTF_8);
    }
}
