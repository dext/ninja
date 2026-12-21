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

package controllers;

import com.google.inject.AbstractModule;
import dao.ArticleDao;
import java.util.Map;
import ninja.utils.NinjaProperties;
import ninja.utils.NinjaTestServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class NinjaTestServerTest {
    private NinjaTestServer ninjaTestServer;

    @AfterEach
    void shutdown() {
        ninjaTestServer.shutdown();
    }

    @Test
    void overrideOfPropertiesWorks() {
        ninjaTestServer = NinjaTestServer.builder()
                .overrideProperties(Map.of("property.that.should.be.overwritten.programmatically", "hooray!"))
                .build();

        NinjaProperties ninjaProperties = ninjaTestServer.getInjector().getInstance(NinjaProperties.class);
        assertThat(ninjaProperties.get("property.that.should.be.overwritten.programmatically")).isEqualTo("hooray!");
    }

    @Test
    void overrideModuleWorks() {
        ArticleDao mockedArticleDao = mock(ArticleDao.class);

        ninjaTestServer = NinjaTestServer.builder()
                .overrideModule(new AbstractModule() {
                    @Override
                    protected void configure() {
                        bind(ArticleDao.class).toInstance(mockedArticleDao);
                    }
                })
                .build();

        assertThat(ninjaTestServer.getInjector().getInstance(ArticleDao.class)).isSameAs(mockedArticleDao);
    }
}
