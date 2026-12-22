package dev.charsheet.pdf;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.charsheet.character.CharacterDocument;
import dev.charsheet.character.SheetCalculator;
import dev.charsheet.content.Attribution;
import dev.charsheet.content.Background;
import dev.charsheet.content.ClassDetails;
import dev.charsheet.content.ContentProvider;
import dev.charsheet.content.Race;
import dev.charsheet.content.Subclass;
import dev.charsheet.rules.Ability;
import dev.charsheet.rules.CharacterClass;
import dev.charsheet.rules.CharacterClass.Progression;
import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

class PdfValuesTest {

    private static final Attribution SRD = new Attribution("open5e", "SRD 5.1", Instant.EPOCH);

    /** A character, the content it needs, and the lines expected from both. */
    private record SharedCase(String about, CharacterDocument document, List<ClassDetails> classes,
            List<Subclass> subclasses, List<Race> races, List<Background> backgrounds, List<String> features,
            List<String> raceTraits) {
    }

    @Test
    void listsTheSameFeaturesAsTheSheet() throws IOException {
        SharedCase shared;
        try (InputStream in = getClass().getResourceAsStream("/features/multiclass.json")) {
            shared = JsonMapper.builder().disable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES).build()
                    .readValue(in, SharedCase.class);
        }
        ContentProvider content = mock(ContentProvider.class);
        shared.classes().forEach(found ->
                when(content.findClass(found.characterClass().name())).thenReturn(Optional.of(found)));
        shared.subclasses().forEach(found ->
                when(content.findSubclass(found.className(), found.name())).thenReturn(Optional.of(found)));
        shared.races().forEach(found -> when(content.findRace(found.name())).thenReturn(Optional.of(found)));
        shared.backgrounds().forEach(found ->
                when(content.findBackground(found.name())).thenReturn(Optional.of(found)));

        Map<String, String> values = PdfValues.of(shared.document(),
                new SheetCalculator(content).calculate(shared.document()), content);

        assertThat(values.get("features").lines()).containsExactlyElementsOf(shared.features());
        assertThat(values.get("raceTraits").lines()).containsExactlyElementsOf(shared.raceTraits());
    }

    @Test
    void showsUsedSlotsButNeverMoreThanThereAre() {
        ContentProvider content = mock(ContentProvider.class);
        when(content.findRace("Human")).thenReturn(
                Optional.of(new Race("Human", 30, Map.of(), List.of(), List.of(), SRD)));
        caster(content, "Wizard", Progression.FULL);
        caster(content, "Warlock", Progression.PACT);
        var document = JsonMapper.builder().disable(DeserializationFeature.FAIL_ON_NULL_FOR_PRIMITIVES).build()
                .readValue("""
                {"race": {"name": "Human"},
                 "classes": [{"characterClass": {"name": "Wizard"}, "level": 3},
                             {"characterClass": {"name": "Warlock"}, "level": 3}],
                 "abilityScores": {"STRENGTH": 10, "DEXTERITY": 10, "CONSTITUTION": 10, "INTELLIGENCE": 16,
                                   "WISDOM": 10, "CHARISMA": 16},
                 "usedSpellSlots": {"1": 1, "2": 9, "7": 1}, "usedPactSlots": 1}
                """, CharacterDocument.class);

        Map<String, String> values = PdfValues.of(document, new SheetCalculator(content).calculate(document), content);

        assertThat(values).containsEntry("spellSlots.1", "4").containsEntry("usedSpellSlots.1", "1")
                .containsEntry("spellSlots.2", "2 + 2 pact").containsEntry("usedSpellSlots.2", "2 + 1 pact")
                .doesNotContainKeys("usedSpellSlots.3", "usedSpellSlots.7");
    }

    private static void caster(ContentProvider content, String name, Progression progression) {
        when(content.findClass(name)).thenReturn(Optional.of(new ClassDetails(
                new CharacterClass(name, 8, Optional.of(Ability.CHARISMA), progression, List.of()), List.of(), "", "",
                List.of(), SRD)));
    }

    @Test
    void leavesOutTheBookOfARaceButKeepsTheMarkOfUnearthedArcana() {
        assertThat(PdfValues.withoutBook("Changeling (Mordenkainen Presents: Monsters of the Multiverse)"))
                .isEqualTo("Changeling");
        assertThat(PdfValues.withoutBook("Glitchling (UA)")).isEqualTo("Glitchling (UA)");
        assertThat(PdfValues.withoutBook("High Elf")).isEqualTo("High Elf");
    }
}
