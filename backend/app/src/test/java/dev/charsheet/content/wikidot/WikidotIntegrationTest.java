package dev.charsheet.content.wikidot;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;
import static org.assertj.core.api.Assertions.tuple;

import com.sun.net.httpserver.HttpServer;
import dev.charsheet.content.Background;
import dev.charsheet.content.ClassDetails;
import dev.charsheet.content.ContentProvider;
import dev.charsheet.content.ContentType;
import dev.charsheet.content.Feature;
import dev.charsheet.content.SearchHit;
import dev.charsheet.content.Race;
import dev.charsheet.content.Spell;
import dev.charsheet.content.Subclass;
import dev.charsheet.content.Trait;
import dev.charsheet.rules.Ability;
import dev.charsheet.rules.CharacterClass;
import dev.charsheet.rules.CharacterClass.Progression;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.InetSocketAddress;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Provider, client and cache together, against PostgreSQL and a fake Wikidot serving invented pages. */
@SpringBootTest(properties = {"content.open5e.mirror-on-startup=false", "content.wikidot.enabled=true"})
@Testcontainers
class WikidotIntegrationTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    /** Path, time and User-Agent of every request the fake site got. */
    private record Request(String path, long nanos, String userAgent) {
    }

    private static final List<Request> REQUESTS = new CopyOnWriteArrayList<>();
    private static final HttpServer WIKIDOT = fakeWikidot();

    @Autowired
    private ContentProvider content;

    @Autowired
    private JdbcClient jdbc;

    @DynamicPropertySource
    static void wikidot(DynamicPropertyRegistry registry) {
        registry.add("content.wikidot.base-url", () -> "http://localhost:" + WIKIDOT.getAddress().getPort());
    }

    @AfterAll
    static void stopWikidot() {
        WIKIDOT.stop(0);
    }

    @BeforeEach
    void emptyCache() {
        jdbc.sql("delete from content_cache").update();
        REQUESTS.clear();
    }

    @Test
    void readsASpellFetchingTheListAndThePageOnceAtMostOnePerSecond() {
        Spell spell = content.findSpell("glimmer lash").orElseThrow();

        assertThat(spell.name()).isEqualTo("Glimmer Lash");
        assertThat(spell.level()).isEqualTo(1);
        assertThat(spell.school()).isEqualTo("Evocation");
        assertThat(spell.castingTime()).isEqualTo("1 bonus action");
        assertThat(spell.range()).isEqualTo("30 feet");
        assertThat(spell.components()).isEqualTo("V, S, M (a thread of moonlight)");
        assertThat(spell.duration()).isEqualTo("Concentration, up to 1 minute");
        assertThat(spell.concentration()).isTrue();
        assertThat(spell.ritual()).isFalse();
        assertThat(spell.description()).isEqualTo("A ribbon of light snaps toward a creature you can see. It takes "
                + "1d8 radiant damage.\n\nFirst invented rule.\nSecond invented rule.\n\nd4 Color\n1 Teal");
        assertThat(spell.higherLevels()).isEqualTo("The damage grows by 1d8 for each slot level above 1st.");
        assertThat(spell.classes()).containsExactly("Bard", "Wizard");
        assertThat(spell.attribution().source()).isEqualTo("wikidot");
        assertThat(spell.attribution().licenseNote()).startsWith("Codex of Testing, via dnd5e.wikidot.com");

        assertThat(content.findSpell("Glimmer Lash")).contains(spell);
        assertThat(REQUESTS).extracting(Request::path).containsExactly("/spells", "/spell:glimmer-lash");
        assertThat(REQUESTS.get(1).nanos() - REQUESTS.get(0).nanos()).isGreaterThanOrEqualTo(900_000_000L);
        assertThat(REQUESTS).extracting(Request::userAgent).containsOnly("dnd5e-charsheet/0.1 (portfolio project)");
    }

    @Test
    void searchesTheListedNamesWithoutFetchingTheirPages() {
        assertThat(content.search("l", ContentType.SPELL)).extracting(SearchHit::name)
                .containsExactly("Glimmer Lash", "Velvet Ward (UA)");
        assertThat(content.search("velvet", ContentType.SPELL)).singleElement()
                .satisfies(hit -> assertThat(hit.attribution().source()).isEqualTo("wikidot"));

        assertThat(REQUESTS).extracting(Request::path).containsExactly("/spells");
    }

    @Test
    @DirtiesContext // the pause would hold for the other tests
    void answersEmptyForUnknownMissingPlaytestAndBrokenPagesAndPausesAfterAFailure() {
        assertThat(content.findSpell("Made Up Spell")).isEmpty();
        assertThat(content.findSpell("Velvet Ward (UA)")).isEmpty();
        assertThat(content.findSpell("Velvet Ward (UA)")).isEmpty();
        assertThat(content.findSpell("Tomorrow's Echo")).isEmpty();
        assertThat(content.findSpell("Broken Charm")).isEmpty();
        assertThat(content.findSpell("Glimmer Lash")).isEmpty();

        // A missing page is asked for once. After the failure Wikidot is left alone for a while.
        assertThat(REQUESTS).extracting(Request::path).containsExactly("/spells", "/spell:velvet-ward-ua",
                "/spell:tomorrows-echo", "/spell:broken-charm");
    }

    @Test
    void offersTheBookVersionsOfARaceOnceItsPageIsKnown() {
        assertThat(content.search("moss", ContentType.RACE)).extracting(SearchHit::name).containsExactly("Mossling");

        Race race = content.findRace("Mossling").orElseThrow();
        assertThat(race.subraces()).containsExactly("Mossling (Codex of Testing)", "Mossling (Unearthed Arcana)");
        assertThat(race.speed()).isEqualTo(25);
        assertThat(race.abilityIncreases()).containsExactly(entry(Ability.WISDOM, 2));
        assertThat(race.traits()).extracting(Trait::name)
                .containsExactly("Ability Score Increase", "Speed", "Damp Skin");
        assertThat(race.traits().get(2).description())
                .isEqualTo("You smell of one of the following.\nd4 Smell\n1 Rain");
        assertThat(race.attribution().licenseNote()).startsWith("Codex of Testing, via dnd5e.wikidot.com");

        assertThat(content.search("moss", ContentType.RACE)).extracting(SearchHit::name)
                .containsExactly("Mossling", "Mossling (Codex of Testing)", "Mossling (Unearthed Arcana)");
        Race playtest = content.findRace("Mossling (Unearthed Arcana)").orElseThrow();
        assertThat(playtest.subraces()).isEmpty();
        assertThat(playtest.speed()).isEqualTo(30);
        assertThat(playtest.traits()).extracting(Trait::name).containsExactly("Ability Score Increase", "Speed",
                "Spore Cloud");
        assertThat(playtest.attribution().licenseNote()).startsWith("Unearthed Arcana 99 - Invented Folk, via");

        assertThat(REQUESTS).extracting(Request::path).containsExactly("/lineage", "/lineage:mossling");
    }

    @Test
    void marksRacesFromUnearthedArcanaAndReadsTraitsInParagraphs() {
        Race race = content.findRace("Pebblefolk (UA)").orElseThrow();

        assertThat(race.abilityIncreases()).isEmpty();
        assertThat(race.traits()).extracting(Trait::name).containsExactly("Ability Score Increase", "Speed",
                "Rolling Start");
        assertThat(race.attribution().licenseNote()).startsWith("Unearthed Arcana 98 - Invented Stones, via");
    }

    @Test
    void readsABackgroundListedOnTheHomePage() {
        assertThat(content.search("", ContentType.BACKGROUND)).extracting(SearchHit::name)
                .containsExactly("Lantern Keeper");

        Background background = content.findBackground("Lantern Keeper").orElseThrow();
        assertThat(background.description()).isEqualTo("You kept the lamps of an invented town burning.\n\n"
                + "Nobody walked home in the dark on your watch.");
        assertThat(background.benefits()).extracting(Trait::name).containsExactly("Skill Proficiencies",
                "Tool Proficiencies", "Languages", "Equipment", "Steady Flame");
        assertThat(background.benefits().getFirst().description()).isEqualTo("Insight, Perception");
        assertThat(background.benefits().get(3).description()).isEqualTo("A lantern, a pouch containing 5 gp");
        assertThat(background.benefits().getLast().description())
                .isEqualTo("Your lantern never goes out by accident.\n\nd4 Flame\n1 Blue");
        assertThat(background.attribution().licenseNote()).startsWith("Codex of Testing, via");
        assertThat(REQUESTS).extracting(Request::path).containsExactly("/", "/background:lantern-keeper");
    }

    @Test
    void readsAClassWithItsTableAndSpellSlots() {
        assertThat(content.search("", ContentType.CLASS)).extracting(SearchHit::name)
                .containsExactly("Gadgeteer", "Lurking Ranger", "Warlock");

        ClassDetails gadgeteer = content.findClass("Gadgeteer").orElseThrow();
        CharacterClass characterClass = gadgeteer.characterClass();
        assertThat(characterClass.hitDie()).isEqualTo(8);
        assertThat(characterClass.spellcastingAbility()).contains(Ability.INTELLIGENCE);
        assertThat(characterClass.progression()).isEqualTo(Progression.HALF_ROUNDED_UP);
        assertThat(characterClass.multiclassRequirement()).containsExactly(
                Set.of(Ability.INTELLIGENCE, Ability.STRENGTH), Set.of(Ability.INTELLIGENCE, Ability.DEXTERITY));
        assertThat(gadgeteer.savingThrows()).containsExactly(Ability.CONSTITUTION, Ability.INTELLIGENCE);
        assertThat(gadgeteer.proficiencies()).isEqualTo("Armor: Light armor\nWeapons: Simple weapons\n"
                + "Saving Throws: Constitution, Intelligence\nSkills: Choose two");
        assertThat(gadgeteer.equipment()).isEqualTo("You start with the following equipment:\n\na toolbox\na spring");
        assertThat(gadgeteer.features()).extracting(Feature::name, Feature::levels).containsExactly(
                tuple("Tinker's Knack", List.of(1)), tuple("Spellcasting", List.of(1)),
                tuple("Spare Parts", List.of(2, 3)), tuple("Ability Score Improvement", List.of(4)));
        assertThat(gadgeteer.attribution().source()).isEqualTo("wikidot");
        assertThat(REQUESTS).extracting(Request::path).containsExactly("/", "/artificer");
    }

    @Test
    void readsSubclassesOfOpen5eClassesAndTellsSameNamesApart() {
        assertThat(content.search("", ContentType.SUBCLASS)).extracting(SearchHit::name)
                .containsExactly("Cogwright", "Seeker (UA)", "Veilblade");
        assertThat(content.searchSubclasses("", "WARLOCK")).extracting(SearchHit::name)
                .containsExactly("Seeker (UA)", "Veilblade");
        assertThat(content.searchSubclasses("seek", "Lurking Ranger")).extracting(SearchHit::name)
                .as("the same name under another class").containsExactly("Seeker (UA)");
        assertThat(content.searchSubclasses("veil", "Gadgeteer")).isEmpty();
        assertThat(content.searchSubclasses("", "Nobody")).isEmpty();

        Subclass veilblade = content.findSubclass("Warlock", "Veilblade").orElseThrow();
        assertThat(veilblade.className()).isEqualTo("Warlock");
        assertThat(veilblade.features()).extracting(Feature::name, Feature::levels).containsExactly(
                tuple("Expanded Spell List", List.of(1)), tuple("Veiled Strike", List.of(1)),
                tuple("Deeper Veil", List.of(6)));
        assertThat(veilblade.features().getFirst().description())
                .isEqualTo("You may pick invented spells.\n\nSpell Level Spells\n1st Glimmer Lash");
        assertThat(veilblade.spellcastingAbility()).isEmpty();
        assertThat(veilblade.attribution().licenseNote()).startsWith("Codex of Testing, via");

        assertThat(content.findSubclass("Warlock", "Seeker (UA)")).hasValueSatisfying(seeker ->
                assertThat(seeker.attribution().licenseNote()).startsWith("Unearthed Arcana 97 - Invented Seekers"));
        assertThat(content.findSubclass("warlock", "VEILBLADE")).isPresent();
        assertThat(content.findSubclass("Gadgeteer", "Veilblade")).isEmpty();
        assertThat(content.findSubclass("Nobody", "Veilblade")).isEmpty();
        assertThat(content.findSubclass("Gadgeteer", "Cogwright")).isEmpty(); // listed, but the page is gone
        assertThat(content.findSubclass("Gadgeteer", "Cogwright")).isEmpty();
        assertThat(REQUESTS).extracting(Request::path)
                .containsExactly("/", "/warlock:veilblade", "/warlock:seeker-ua", "/artificer:cogwright");
    }

    @Test
    void searchesAtTheSameTimeFetchTheListOnce() throws Exception {
        try (var threads = Executors.newFixedThreadPool(3)) {
            var searches = List.of("g", "gl", "gli").stream()
                    .map(query -> threads.submit(() -> content.search(query, ContentType.SPELL)))
                    .toList();
            for (var search : searches) {
                assertThat(search.get()).extracting(SearchHit::name).containsExactly("Glimmer Lash");
            }
        }
        assertThat(REQUESTS).extracting(Request::path).containsExactly("/spells");
    }

    private static HttpServer fakeWikidot() {
        try {
            HttpServer server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
            server.createContext("/", exchange -> {
                String path = exchange.getRequestURI().getPath();
                REQUESTS.add(new Request(path, System.nanoTime(), exchange.getRequestHeaders().getFirst("User-Agent")));
                String name = path.equals("/") ? "index" : path.substring(1).replace(':', '_');
                String file = "/wikidot/" + name + ".html";
                try (InputStream page = WikidotIntegrationTest.class.getResourceAsStream(file)) {
                    if (path.equals("/spell:broken-charm") || page == null) {
                        exchange.sendResponseHeaders(path.equals("/spell:broken-charm") ? 500 : 404, -1);
                    } else {
                        byte[] body = page.readAllBytes();
                        exchange.getResponseHeaders().add("Content-Type", "text/html; charset=utf-8");
                        exchange.sendResponseHeaders(200, body.length);
                        exchange.getResponseBody().write(body);
                    }
                }
                exchange.close();
            });
            server.start();
            return server;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
