package dev.charsheet.character;

import static org.assertj.core.api.Assertions.assertThat;

import dev.charsheet.content.ContentType;
import dev.charsheet.content.cache.CachedEntry;
import dev.charsheet.content.cache.ContentCache;
import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;
import org.springframework.web.context.WebApplicationContext;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** The HTTP API against PostgreSQL, with the shortened SRD answers of the Open5e tests in the cache. */
@SpringBootTest(properties = "content.open5e.mirror-on-startup=false")
@Testcontainers
class CharacterApiTest {

    @Container
    @ServiceConnection
    static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:18-alpine");

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private ContentCache cache;

    @Autowired
    private JsonMapper json;

    private MockMvcTester mvc;

    @BeforeEach
    void setUp() throws IOException {
        mvc = MockMvcTester.from(context);
        for (String endpoint : List.of("species", "classes", "items")) {
            seed(endpoint);
        }
    }

    @Test
    void storesDraftsAndChangesThem() {
        MvcTestResult created = post("/api/characters", """
                {"name": "Vex"}
                """);
        assertThat(created).hasStatus(HttpStatus.CREATED).bodyJson().extractingPath("$.name").isEqualTo("Vex");
        String location = created.getResponse().getHeader(HttpHeaders.LOCATION);

        assertThat(mvc.get().uri(location)).hasStatusOk().bodyJson().extractingPath("$.classes").asArray().isEmpty();
        assertThat(mvc.put().uri(location).contentType(MediaType.APPLICATION_JSON).content("""
                {"name": "Vex the Bold"}
                """)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.get().uri("/api/characters")).hasStatusOk().bodyJson().extractingPath("$[*].name").asArray()
                .contains("Vex the Bold");
    }

    @Test
    void answersNotFoundForUnknownCharacters() {
        String unknown = "/api/characters/" + UUID.randomUUID();

        assertThat(mvc.get().uri(unknown)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.put().uri(unknown).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void calculatesFromOpen5eContentWithExplanations() {
        MvcTestResult sheet = post("/api/sheet", """
                {"race": {"name": "High Elf", "source": "open5e"},
                 "classes": [{"characterClass": {"name": "Warlock", "source": "open5e"}, "level": 1}],
                 "abilityScores": {"STRENGTH": 8, "DEXTERITY": 14, "CONSTITUTION": 14,
                                   "INTELLIGENCE": 10, "WISDOM": 10, "CHARISMA": 16},
                 "armor": {"name": "Chain Shirt", "source": "open5e"}}
                """);

        assertThat(sheet).hasStatusOk();
        assertThat(sheet).bodyJson().extractingPath("$.abilities.DEXTERITY.score.parts[*].label").asArray()
                .containsExactly("Base", "High Elf");
        assertThat(sheet).bodyJson().extractingPath("$.armorClass.total").isEqualTo(15);
        assertThat(sheet).bodyJson().extractingPath("$.speed.total").isEqualTo(30);
        assertThat(sheet).bodyJson().extractingPath("$.hitPointMaximum.total").isEqualTo(10);
        assertThat(sheet).bodyJson().extractingPath("$.spellcasting[0].spellSaveDc.total").isEqualTo(13);
        assertThat(sheet).bodyJson().extractingPath("$.pactMagic.slots").isEqualTo(1);
    }

    @Test
    void saysWhatIsMissingInsteadOfCalculating() {
        assertThat(post("/api/sheet", "{}")).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT).bodyJson()
                .extractingPath("$.problems").asArray()
                .containsExactly("Enter all six ability scores", "Choose a race", "Add a class");
    }

    @Test
    void deletesCharacters() {
        String location = post("/api/characters", """
                {"name": "Doomed"}
                """).getResponse().getHeader(HttpHeaders.LOCATION);

        assertThat(mvc.delete().uri(location)).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.get().uri(location)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.delete().uri(location)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void searchesContentAndShowsDetails() {
        assertThat(mvc.get().uri("/api/content/search?type=RACE&query=elf")).hasStatusOk().bodyJson()
                .extractingPath("$[*].name").asArray().containsExactly("Elf", "Half-Elf", "High Elf");
        assertThat(mvc.get().uri("/api/content/search?type=RACE&query=elf")).bodyJson()
                .extractingPath("$[0].attribution.source").isEqualTo("open5e");
        assertThat(mvc.get().uri("/api/content/classes/warlock")).hasStatusOk().bodyJson()
                .extractingPath("$.equipment").asString().contains("light crossbow");
        assertThat(mvc.get().uri("/api/content/items/Spear")).hasStatusOk().bodyJson()
                .extractingPath("$.weapon.damageDice").isEqualTo("1d6");
        assertThat(mvc.get().uri("/api/content/races/Changeling")).hasStatus(HttpStatus.NOT_FOUND);
    }

    private MvcTestResult post(String uri, String body) {
        return mvc.post().uri(uri).contentType(MediaType.APPLICATION_JSON).content(body).exchange();
    }

    private void seed(String endpoint) throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/open5e/" + endpoint + ".json")) {
            List<CachedEntry> entries = new ArrayList<>();
            for (JsonNode node : json.readTree(in).path("results")) {
                ContentType type = switch (endpoint) {
                    case "species" -> ContentType.RACE;
                    case "items" -> ContentType.ITEM;
                    default -> node.path("subclass_of").isNull() ? ContentType.CLASS : ContentType.SUBCLASS;
                };
                entries.add(new CachedEntry("open5e", type, node.path("key").asString(),
                        node.path("name").asString(), node.toString(), "SRD 5.1, CC-BY-4.0", Instant.EPOCH));
            }
            cache.saveAll(entries);
        }
    }
}
