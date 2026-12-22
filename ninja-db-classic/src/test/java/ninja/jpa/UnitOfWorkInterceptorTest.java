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

package ninja.jpa;

import org.aopalliance.intercept.MethodInvocation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@ExtendWith(MockitoExtension.class)
class UnitOfWorkInterceptorTest {
    @Mock
    MethodInvocation methodInvocation;

    @Mock
    com.google.inject.persist.UnitOfWork unitOfWork;

    private final UnitOfWorkInterceptor unitOfWorkInterceptor = new UnitOfWorkInterceptor();

    @BeforeEach
    void setUp() {
        unitOfWorkInterceptor.unitOfWork = unitOfWork;
    }

    @Test
    void joinsAUnitOfWorkThatIsAlreadyStarted() throws Throwable {
        unitOfWorkInterceptor.didWeStartWork.set(true);

        unitOfWorkInterceptor.invoke(methodInvocation);

        verifyNoInteractions(unitOfWork);
        verify(methodInvocation).proceed();
    }

    @Test
    void startsAndEndsANewUnitOfWork() throws Throwable {
        unitOfWorkInterceptor.invoke(methodInvocation);

        InOrder inOrder = inOrder(unitOfWork, methodInvocation);
        inOrder.verify(unitOfWork).begin();
        inOrder.verify(methodInvocation).proceed();
        inOrder.verify(unitOfWork).end();
    }
}
