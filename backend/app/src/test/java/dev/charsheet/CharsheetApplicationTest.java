package dev.charsheet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest(properties = "content.open5e.mirror-on-startup=false")
@Testcontainers
class CharsheetApplicationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private WebApplicationContext context;

    @Test
    void startsAndRunsFlywayAgainstPostgres() {
        Boolean historyTableExists = jdbc.sql("select to_regclass('flyway_schema_history') is not null")
                .query(Boolean.class)
                .single();

        assertThat(historyTableExists).isTrue();
    }

    @Test
    void letsBrowsersKeepTheBuiltFilesOfTheFrontendForAYear() {
        MockMvcTester mvc = MockMvcTester.from(context, builder -> builder.apply(springSecurity()).build());

        assertThat(mvc.get().uri("/_app/immutable/probe.js")).hasStatusOk()
                .hasHeader(HttpHeaders.CACHE_CONTROL, "max-age=31536000, public, immutable");
        assertThat(mvc.get().uri("/api/me")).headers().hasValue(HttpHeaders.CACHE_CONTROL,
                "no-cache, no-store, max-age=0, must-revalidate");
    }
}
