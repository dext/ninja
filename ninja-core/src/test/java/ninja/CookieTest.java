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

package ninja;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CookieTest {
    @Test
    void builderRejectsNullKeys() {
        assertThrows(NullPointerException.class, () -> Cookie.builder(null, ""));
    }

    @Test
    void builderRejectsNullValues() {
        assertThrows(NullPointerException.class, () -> Cookie.builder("", null));
    }

    @Test
    void builderSetsNameAndValueAndDefaults() {
        Cookie cookie = Cookie.builder("key", "value").build();

        assertEquals("key", cookie.getName());
        assertEquals("value", cookie.getValue());
        assertEquals(-1, cookie.getMaxAge());
        assertEquals("/", cookie.getPath());
        assertNull(cookie.getSameSite());
    }

    @Test
    void builderCopiesSameSite() {
        Cookie lax = Cookie.builder("key", "value").setSameSite(Cookie.SameSite.LAX).build();

        Cookie copy = Cookie.builder(lax).setMaxAge(0).build();

        assertEquals(Cookie.SameSite.LAX, copy.getSameSite());
    }

    @Test
    void sameSiteTakesPartInEquals() {
        Cookie lax = Cookie.builder("key", "value").setSameSite(Cookie.SameSite.LAX).build();
        Cookie strict = Cookie.builder(lax).setSameSite(Cookie.SameSite.STRICT).build();

        assertNotEquals(lax, strict);
        assertEquals(lax, Cookie.builder(lax).build());
        assertEquals(lax.hashCode(), Cookie.builder(lax).build().hashCode());
    }
}
