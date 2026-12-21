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

package ninja.migrations;

import com.google.inject.AbstractModule;
import com.google.inject.Guice;
import com.google.inject.Injector;
import java.util.Map;
import java.util.stream.Stream;
import ninja.migrations.flyway.MigrationEngineFlyway;
import ninja.utils.NinjaConstant;
import ninja.utils.NinjaMode;
import ninja.utils.NinjaProperties;
import ninja.utils.NinjaPropertiesImpl;
import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.params.provider.Arguments.argumentSet;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class MigrationEngineFlywayTest {
    @Mock
    private FluentConfiguration configuration;

    @Mock
    private Flyway flyway;

    @BeforeEach
    void setUp() {
        when(configuration.dataSource("testurl", "testuser", "testpassword")).thenReturn(configuration);
        when(configuration.load()).thenReturn(flyway);
    }

    @Test
    void testModeCleansTheSchemaFirst() {
        migrate(NinjaMode.test, Map.of());

        InOrder inOrder = inOrder(configuration, flyway);
        inOrder.verify(configuration).dataSource("testurl", "testuser", "testpassword");
        inOrder.verify(configuration).load();
        inOrder.verify(flyway).clean();
        inOrder.verify(flyway).migrate();
    }

    @ParameterizedTest
    @MethodSource
    void keepsTheSchema(NinjaMode mode, Map<String, String> customProperties) {
        migrate(mode, customProperties);

        InOrder inOrder = inOrder(configuration, flyway);
        inOrder.verify(configuration).dataSource("testurl", "testuser", "testpassword");
        inOrder.verify(configuration).load();
        inOrder.verify(flyway).migrate();
        verify(flyway, never()).clean();
    }

    static Stream<Arguments> keepsTheSchema() {
        return Stream.of(
                argumentSet("test mode without drop", NinjaMode.test,
                        Map.of(NinjaConstant.NINJA_MIGRATION_DROP_SCHEMA, "false")),
                argumentSet("prod mode", NinjaMode.prod, Map.of()));
    }

    @Test
    void usesACustomLocation() {
        migrate(NinjaMode.prod, Map.of(NinjaConstant.NINJA_MIGRATION_LOCATIONS, "location"));

        InOrder inOrder = inOrder(configuration, flyway);
        inOrder.verify(configuration).locations("location");
        inOrder.verify(flyway).migrate();
    }

    @Test
    void usesACustomSchema() {
        migrate(NinjaMode.prod, Map.of(NinjaConstant.NINJA_MIGRATION_SCHEMAS, "schema"));

        InOrder inOrder = inOrder(configuration, flyway);
        inOrder.verify(configuration).schemas("schema");
        inOrder.verify(flyway).migrate();
    }

    private void migrate(NinjaMode mode, Map<String, String> customProperties) {
        NinjaPropertiesImpl ninjaProperties = NinjaPropertiesImpl.builder().withMode(mode).build();
        ninjaProperties.setProperty(NinjaConstant.DB_CONNECTION_URL, "testurl");
        ninjaProperties.setProperty(NinjaConstant.DB_CONNECTION_USERNAME, "testuser");
        ninjaProperties.setProperty(NinjaConstant.DB_CONNECTION_PASSWORD, "testpassword");
        customProperties.forEach(ninjaProperties::setProperty);

        Injector injector = Guice.createInjector(new AbstractModule() {
            @Override
            protected void configure() {
                bind(NinjaProperties.class).toInstance(ninjaProperties);
                install(new MigrationClassicModule());
                bind(FluentConfiguration.class).toInstance(configuration);
            }
        });
        injector.getInstance(MigrationEngineFlyway.class).migrate();
    }
}
