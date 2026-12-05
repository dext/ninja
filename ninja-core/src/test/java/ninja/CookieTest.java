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

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class CookieTest {

    @Test
    public void testThatBuilderRejectsNullKeys() {
        boolean gotException = false;
        try {
            Cookie.builder(null, "");
        } catch (NullPointerException nullPointerException ){
            gotException = true;
        }
        assertTrue(gotException);
    }
    
    @Test
    public void testThatBuilderRejectsNullValues() {
        boolean gotException = false;
        
        try {
            Cookie.builder("", null);
        } catch (NullPointerException nullPointerException ){
            gotException = true;
        }
        
        assertTrue(gotException);
    }
    
    @Test
    public void testThatBuilderWorks() {
        
           Cookie cookie = Cookie.builder("key", "value").build();
           
           assertEquals("key", cookie.getName());
           assertEquals("value", cookie.getValue());
           assertEquals(-1, cookie.getMaxAge());
           assertEquals("/", cookie.getPath());
           assertEquals(null, cookie.getSameSite());

    }

    @Test
    public void builderCopiesSameSite() {
        Cookie lax = Cookie.builder("key", "value").setSameSite(Cookie.SameSite.LAX).build();

        Cookie copy = Cookie.builder(lax).setMaxAge(0).build();

        assertEquals(Cookie.SameSite.LAX, copy.getSameSite());
    }

    @Test
    public void sameSiteTakesPartInEquals() {
        Cookie lax = Cookie.builder("key", "value").setSameSite(Cookie.SameSite.LAX).build();
        Cookie strict = Cookie.builder(lax).setSameSite(Cookie.SameSite.STRICT).build();

        assertNotEquals(lax, strict);
        assertEquals(lax, Cookie.builder(lax).build());
        assertEquals(lax.hashCode(), Cookie.builder(lax).build().hashCode());
    }

}
