package dev.charsheet.content.open5e;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import dev.charsheet.content.ContentProvider;
import dev.charsheet.content.ContentType;
import dev.charsheet.content.SearchHit;
import dev.charsheet.content.cache.ContentCache;
import dev.charsheet.rules.CharacterClass.Progression;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.ResponseCreator;
import org.springframework.web.client.RestClient;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Mirror, cache and provider together, against PostgreSQL and a fake Open5e. */
@SpringBootTest(properties = "content.open5e.mirror-on-startup=false")
@Testcontainers
class Open5eIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    private static final String BASE = "https://open5e.test/v2";
    private static final List<String> ENDPOINTS = List.of("species", "classes", "backgrounds", "spells", "items");

    @Autowired
    private ContentCache cache;

    @Autowired
    private ContentProvider content;

    @Autowired
    private JdbcClient jdbc;

    @Autowired
    private ApplicationContext context;

    @BeforeEach
    void emptyCache() {
        jdbc.sql("delete from content_cache").update();
    }

    @Test
    void mirrorsOnceRetriesWhatFailedAndAnswersFromTheCache() {
        var builder = RestClient.builder();
        var server = MockRestServiceServer.bindTo(builder).ignoreExpectOrder(true).build();
        var mirror = new Open5eMirror(new Open5eClient(builder, BASE), cache,
                Clock.fixed(Fixtures.FETCHED_AT, ZoneOffset.UTC), true);

        for (String endpoint : ENDPOINTS) {
            server.expect(requestTo(BASE + "/" + endpoint + "/?document__key=srd-2014&limit=500"))
                    .andRespond(endpoint.equals("species") ? withServerError() : page(endpoint));
        }
        mirror.mirrorMissing();
        server.verify();
        assertThat(content.findRace("Elf")).isEmpty();

        server.reset();
        server.expect(requestTo(BASE + "/species/?document__key=srd-2014&limit=500")).andRespond(page("species"));
        mirror.mirrorMissing();
        server.verify();

        assertThat(content.findRace("high elf")).hasValueSatisfying(race -> assertThat(race.speed()).isEqualTo(30));
        assertThat(content.findClass("WARLOCK")).hasValueSatisfying(warlock ->
                assertThat(warlock.characterClass().progression()).isEqualTo(Progression.PACT));
        assertThat(content.findSubclass("Warlock", "The Fiend")).isPresent();
        assertThat(content.findSubclass("Paladin", "The Fiend")).isEmpty();
        assertThat(content.findBackground("Acolyte")).isPresent();
        assertThat(content.findSpell("Bless")).isPresent();
        assertThat(content.findItem("Chain Shirt")).hasValueSatisfying(item ->
                assertThat(item.attribution().fetchedAt()).isEqualTo(Fixtures.FETCHED_AT));
    }

    @Test
    void asksOnlyOpen5eUnlessWikidotIsSwitchedOn() {
        assertThat(context.getBeansOfType(ContentProvider.class)).containsOnlyKeys("compositeContentProvider",
                "open5eProvider");
    }

    @Test
    void searchPrefersNamesStartingWithTheQueryAndTakesItLiterally() {
        var builder = RestClient.builder();
        var server = MockRestServiceServer.bindTo(builder).ignoreExpectOrder(true).build();
        for (String endpoint : ENDPOINTS) {
            server.expect(requestTo(BASE + "/" + endpoint + "/?document__key=srd-2014&limit=500"))
                    .andRespond(page(endpoint));
        }
        new Open5eMirror(new Open5eClient(builder, BASE), cache, Clock.systemUTC(), true).mirrorMissing();

        assertThat(content.search("bl", ContentType.SPELL)).extracting(SearchHit::name)
                .containsExactly("Bless", "Blindness/Deafness", "Eldritch Blast");
        assertThat(content.search("%", ContentType.SPELL)).isEmpty();
    }

    private static ResponseCreator page(String endpoint) {
        return withSuccess(Fixtures.page(endpoint), MediaType.APPLICATION_JSON);
    }
}
