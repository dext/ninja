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

package ninja.session;

import ninja.Cookie;
import ninja.utils.NinjaConstant;
import ninja.utils.NinjaProperties;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import com.google.inject.Inject;
import com.google.inject.Singleton;

/**
 * Checks {@link NinjaConstant#sessionSameSite} once, when the application
 * starts. {@link SessionImpl} is created for every request, so without this
 * check a bad value would let the application start and then fail every
 * request.
 */
@NullMarked
@Singleton
public class SessionSameSiteCheck {

    private static final Logger logger = LoggerFactory.getLogger(SessionSameSiteCheck.class);

    @Inject
    public SessionSameSiteCheck(NinjaProperties ninjaProperties) {
        Cookie.@Nullable SameSite sameSite = SessionImpl.parseSameSite(
                ninjaProperties.get(NinjaConstant.sessionSameSite));
        boolean secure = ninjaProperties.getBooleanWithDefault(NinjaConstant.sessionTransferredOverHttpsOnly, true);
        if (sameSite == Cookie.SameSite.NONE && !secure) {
            logger.warn("{}=None without {}=true: browsers reject a SameSite=None cookie that is not Secure,"
                    + " so the session cookie will not be stored",
                    NinjaConstant.sessionSameSite, NinjaConstant.sessionTransferredOverHttpsOnly);
        }
    }
}
