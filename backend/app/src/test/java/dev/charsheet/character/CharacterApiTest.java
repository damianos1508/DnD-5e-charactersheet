package dev.charsheet.character;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

import dev.charsheet.content.ContentType;
import dev.charsheet.content.cache.CachedEntry;
import dev.charsheet.content.cache.ContentCache;
import dev.charsheet.pdf.MiniForm;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.interactive.form.PDAcroForm;
import org.apache.pdfbox.pdmodel.interactive.form.PDCheckBox;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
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

    @Autowired
    private DocumentSizeLimit sizeLimit;

    private MockMvcTester mvc;

    @DynamicPropertySource
    static void pdfTemplate(DynamicPropertyRegistry registry) throws IOException {
        Path form = MiniForm.write(Files.createTempDirectory("charsheet").resolve("form.pdf"));
        form.toFile().deleteOnExit();
        registry.add("charsheet.pdf.template", form::toString);
    }

    @BeforeEach
    void setUp() throws IOException {
        mvc = MockMvcTester.from(context, builder -> builder.apply(springSecurity()).addFilters(sizeLimit).build());
        for (String endpoint : List.of("species", "classes", "items", "spells")) {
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
        assertThat(put(location, "Vex the Bold", version(location), "tab")).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.get().uri("/api/characters")).hasStatusOk().bodyJson().extractingPath("$[*].name").asArray()
                .contains("Vex the Bold");
    }

    @Test
    void answersNotFoundForUnknownCharacters() {
        String unknown = "/api/characters/" + UUID.randomUUID();

        assertThat(mvc.get().uri(unknown)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(put(unknown, "Vex", Instant.EPOCH.toString(), "tab")).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void refusesAChangeToAnOlderVersionThanTheStoredOne() {
        String vex = post("/api/characters", "{}").getResponse().getHeader(HttpHeaders.LOCATION);
        String first = version(vex);

        MvcTestResult laptop = put(vex, "Laptop", first, "laptop");
        assertThat(laptop).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(laptop.getResponse().getHeader("Character-Version")).isEqualTo(version(vex)).isNotEqualTo(first);
        assertThat(put(vex, "Phone", first, "phone")).hasStatus(HttpStatus.PRECONDITION_FAILED);
        // Sent before the answer to its first change arrived.
        assertThat(put(vex, "Laptop again", first, "laptop")).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.get().uri(vex)).bodyJson().extractingPath("$.name").isEqualTo("Laptop again");

        assertThat(put(vex, "Phone", version(vex), "phone")).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(put(vex, "Laptop", first, "laptop")).hasStatus(HttpStatus.PRECONDITION_FAILED);
        assertThat(mvc.put().uri(vex).with(csrf()).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(mvc.get().uri(vex)).bodyJson().extractingPath("$.name").isEqualTo("Phone");
    }

    @Test
    void calculatesFromOpen5eContentWithExplanations() {
        MvcTestResult sheet = post("/api/sheet", """
                {"race": {"name": "High Elf", "source": "open5e"},
                 "classes": [{"characterClass": {"name": "Warlock", "source": "open5e"}, "level": 1}],
                 "abilityScores": {"STRENGTH": 8, "DEXTERITY": 14, "CONSTITUTION": 14,
                                   "INTELLIGENCE": 10, "WISDOM": 10, "CHARISMA": 16},
                 "armor": {"name": "Chain Shirt", "source": "open5e"},
                 "equipmentProficiencies": ["LIGHT_ARMOR", "SIMPLE_WEAPONS"]}
                """);

        assertThat(sheet).hasStatusOk();
        assertThat(sheet).bodyJson().extractingPath("$.warnings").asArray().containsExactly("Chain Shirt needs"
                + " proficiency with medium armor: disadvantage on Strength and Dexterity rolls, no spellcasting");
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

        assertThat(mvc.delete().uri(location).with(csrf())).hasStatus(HttpStatus.NO_CONTENT);
        assertThat(mvc.get().uri(location)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.delete().uri(location).with(csrf())).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void searchesContentAndShowsDetails() {
        assertThat(mvc.get().uri("/api/content/search?type=RACE&query=elf")).hasStatusOk().bodyJson()
                .extractingPath("$[*].name").asArray().containsExactly("Elf", "Half-Elf", "High Elf");
        assertThat(mvc.get().uri("/api/content/search?type=SUBCLASS&forClass=warlock")).hasStatusOk().bodyJson()
                .extractingPath("$[*].name").asArray().containsExactly("The Fiend");
        assertThat(mvc.get().uri("/api/content/search?type=SUBCLASS&forClass=Paladin")).hasStatusOk().bodyJson()
                .extractingPath("$").asArray().isEmpty();
        assertThat(mvc.get().uri("/api/content/search?type=SUBCLASS&forClass={blank}", " "))
                .as("blank means every class")
                .hasStatusOk().bodyJson().extractingPath("$[*].name").asArray().containsExactly("The Fiend");
        assertThat(mvc.get().uri("/api/content/search?type=RACE&query=elf")).bodyJson()
                .extractingPath("$[0].attribution.source").isEqualTo("open5e");
        assertThat(mvc.get().uri("/api/content/classes?name=warlock")).hasStatusOk().bodyJson()
                .extractingPath("$.equipment").asString().contains("light crossbow");
        assertThat(mvc.get().uri("/api/content/subclasses?forClass=warlock&name=the fiend")).hasStatusOk().bodyJson()
                .extractingPath("$.features[0].name").isEqualTo("Dark One's Blessing");
        assertThat(mvc.get().uri("/api/content/subclasses?forClass=Paladin&name=The Fiend"))
                .as("a subclass of another class").hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.get().uri("/api/content/items?name=Spear")).hasStatusOk().bodyJson()
                .extractingPath("$.weapon.damageDice").isEqualTo("1d6");
        assertThat(mvc.get().uri("/api/content/races?name=Changeling")).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(mvc.get().uri("/api/content/spells?name={name}", "Blindness/Deafness")).hasStatusOk().bodyJson()
                .extractingPath("$.level").isEqualTo(2);
        assertThat(mvc.get().uri("/api/content/classes?name={name}", "50% Blood/Hunter"))
                .as("a name the player made up").hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void exportsAFilledPdf() throws IOException {
        String location = post("/api/characters", """
                {"name": "Vex", "race": {"name": "High Elf", "source": "open5e"},
                 "classes": [{"characterClass": {"name": "Warlock", "source": "open5e"},
                              "subclass": {"name": "The Fiend", "source": "open5e"}, "level": 1}],
                 "abilityScores": {"STRENGTH": 8, "DEXTERITY": 14, "CONSTITUTION": 14,
                                   "INTELLIGENCE": 10, "WISDOM": 10, "CHARISMA": 16},
                 "attacks": [{"name": "Eldritch Blast", "ability": "CHARISMA", "proficient": true,
                              "damage": "1d10 force", "modifierOnDamage": false}],
                 "equipmentProficiencies": ["SHIELDS"], "otherWeapons": "Rapiers",
                 "languages": ["Common", " ", "Infernal", "Elvish", "Dwarvish", "Giant", "Gnomish", "Sylvan"]}
                """).getResponse().getHeader(HttpHeaders.LOCATION);
        String draft = post("/api/characters", "{}").getResponse().getHeader(HttpHeaders.LOCATION);

        MvcTestResult export = mvc.get().uri(location + "/pdf").exchange();

        assertThat(mvc.get().uri("/api/pdf")).hasStatusOk().bodyJson().extractingPath("$.available").isEqualTo(true);
        assertThat(export).hasStatusOk().hasContentType(MediaType.APPLICATION_PDF);
        assertThat(export.getResponse().getHeader(HttpHeaders.CONTENT_DISPOSITION)).contains("Vex.pdf");
        try (PDDocument pdf = Loader.loadPDF(export.getResponse().getContentAsByteArray())) {
            PDAcroForm form = pdf.getDocumentCatalog().getAcroForm();
            assertThat(form.getField("Charaktername_page1").getValueAsString()).isEqualTo("Vex");
            assertThat(form.getField("Volk").getValueAsString()).isEqualTo("High Elf");
            assertThat(form.getField("StrMod").getValueAsString()).isEqualTo("-1");
            assertThat(form.getField("Bonus1").getValueAsString()).isEqualTo("+5");
            assertThat(form.getField("Schaden1").getValueAsString()).isEqualTo("1d10");
            assertThat(form.getField("Schadentyp1").getValueAsString()).isEqualTo("force");
            assertThat(form.getField("Klassenmerkmale1").getValueAsString())
                    .startsWith("Warlock 1: Otherworldly Patron\nWarlock 1: Pact");
            assertThat(form.getField("Sprache1").getValueAsString()).isEqualTo("Common");
            assertThat(form.getField("Sprache2").getValueAsString()).as("no gap for a blank line")
                    .isEqualTo("Infernal");
            assertThat(form.getField("SonstigeWaffen").getValueAsString()).isEqualTo("Rapiers");
            assertThat(((PDCheckBox) form.getField("SchildeProf")).isChecked()).isTrue();
            assertThat(new PDFTextStripper().getText(pdf)).as("the seventh language has no line on the sheet")
                    .contains("Languages", "Sylvan").doesNotContain("Gnomish");
        }
        assertThat(mvc.get().uri(draft + "/pdf")).hasStatus(HttpStatus.UNPROCESSABLE_CONTENT);
        assertThat(mvc.get().uri("/api/characters/" + UUID.randomUUID() + "/pdf")).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    void withoutLoginEverythingBelongsToTheLocalPlayerAndWritesNeedTheCsrfToken() {
        assertThat(mvc.get().uri("/api/me")).hasStatusOk().bodyJson().isLenientlyEqualTo("""
                {"loginEnabled": false, "id": "local", "name": null}
                """);
        assertThat(mvc.post().uri("/api/characters").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .hasStatus(HttpStatus.FORBIDDEN);
        assertThat(post("/api/characters", "{\"name\": \"Mine\"}")).hasStatus(HttpStatus.CREATED);
    }

    @Test
    void refusesDocumentsAboveTheSizeLimit() {
        String name = "x".repeat((int) DocumentSizeLimit.MAX_BYTES);
        assertThat(post("/api/sheet", "{\"name\": \"" + name + "\"}")).hasStatus(HttpStatus.CONTENT_TOO_LARGE);
        assertThat(mvc.post().uri("/api/sheet").with(csrf()).header(HttpHeaders.TRANSFER_ENCODING, "chunked")
                .contentType(MediaType.APPLICATION_JSON).content("{}")).hasStatus(HttpStatus.LENGTH_REQUIRED);
    }

    @Test
    void refusesTextsTheDatabaseCannotStore() {
        String nul = "{\"name\": \"Thorn\", \"notes\": \"a\\u0000b\"}";
        assertThat(post("/api/characters", nul)).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(post("/api/characters", nul.replace("notes", "player"))).hasStatus(HttpStatus.BAD_REQUEST);
        assertThat(mvc.get().uri("/api/content/spells?name={name}", "a\0b")).hasStatus(HttpStatus.BAD_REQUEST);
    }

    @Test
    void withoutLoginAnswersOnlyUnderTheNamesOfThisComputer() {
        for (String name : List.of("evil.example", "localhost.evil.example", "192.168.0.5")) {
            assertThat(mvc.get().uri("http://" + name + ":8081/api/characters")).as(name)
                    .hasStatus(HttpStatus.BAD_REQUEST);
        }
        for (String name : List.of("localhost", "127.0.0.1", "[::1]")) {
            assertThat(mvc.get().uri("http://" + name + ":8081/api/characters")).as(name).hasStatusOk();
        }
    }

    @Test
    void refusesWeightsThatTakeLongToAdd() {
        String line = "{\"inventory\": [{\"quantity\": 1, \"weight\": %s}]}";
        for (String weight : List.of("1e5000000", "1e-5000000", "1e2147483648")) {
            assertThat(post("/api/sheet", line.formatted(weight))).as(weight).hasStatus(HttpStatus.BAD_REQUEST);
            assertThat(post("/api/characters", line.formatted(weight))).as(weight).hasStatus(HttpStatus.BAD_REQUEST);
        }
        assertThat(post("/api/characters", line.formatted("1.5e-7")))
                .as("a small number as JavaScript writes it").hasStatus(HttpStatus.CREATED);
    }

    private MvcTestResult put(String uri, String name, String version, String tab) {
        return mvc.put().uri(uri).with(csrf()).header("Character-Version", version).header("Character-Tab", tab)
                .contentType(MediaType.APPLICATION_JSON).content("{\"name\": \"" + name + "\"}").exchange();
    }

    private String version(String uri) {
        return mvc.get().uri(uri).exchange().getResponse().getHeader("Character-Version");
    }

    private MvcTestResult post(String uri, String body) {
        return mvc.post().uri(uri).with(csrf()).contentType(MediaType.APPLICATION_JSON).content(body).exchange();
    }

    private void seed(String endpoint) throws IOException {
        try (InputStream in = getClass().getResourceAsStream("/open5e/" + endpoint + ".json")) {
            List<CachedEntry> entries = new ArrayList<>();
            for (JsonNode node : json.readTree(in).path("results")) {
                ContentType type = switch (endpoint) {
                    case "species" -> ContentType.RACE;
                    case "items" -> ContentType.ITEM;
                    case "spells" -> ContentType.SPELL;
                    default -> node.path("subclass_of").isNull() ? ContentType.CLASS : ContentType.SUBCLASS;
                };
                entries.add(new CachedEntry("open5e", type, node.path("key").asString(),
                        node.path("name").asString(), node.toString(), "SRD 5.1, CC-BY-4.0", Instant.EPOCH));
            }
            cache.saveAll(entries);
        }
    }
}
