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

#set( $symbol_pound = '#' )
#set( $symbol_dollar = '$' )
#set( $symbol_escape = '\' )
/**
 * Copyright (C) 2013 the original author or authors.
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

import dao.ArticleDao;
import ninja.Result;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ApiControllerMockTest {
    @Mock
    private ArticleDao articleDao;

    private ApiController apiController;

    @BeforeEach
    void setupTest() {
        apiController = new ApiController();
        apiController.articleDao = articleDao;
    }

    @Test
    void postArticleReturnsOkWhenArticleDaoReturnsTrue() {
        when(articleDao.postArticle(null, null)).thenReturn(true);

        Result result = apiController.postArticleJson(null, null);

        assertEquals(200, result.getStatusCode());
    }

    @Test
    void postArticleReturnsNotFoundWhenArticleDaoReturnsFalse() {
        when(articleDao.postArticle(null, null)).thenReturn(false);

        Result result = apiController.postArticleJson(null, null);

        assertEquals(404, result.getStatusCode());
    }
}
