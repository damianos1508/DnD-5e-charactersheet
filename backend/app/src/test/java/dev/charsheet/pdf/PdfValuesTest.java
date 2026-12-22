package dev.charsheet.pdf;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import dev.charsheet.character.CharacterDocument;
import dev.charsheet.character.SheetCalculator;
import dev.charsheet.content.Background;
import dev.charsheet.content.ClassDetails;
import dev.charsheet.content.ContentProvider;
import dev.charsheet.content.Race;
import dev.charsheet.content.Subclass;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.json.JsonMapper;

class PdfValuesTest {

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
    void leavesOutTheBookOfARaceButKeepsTheMarkOfUnearthedArcana() {
        assertThat(PdfValues.withoutBook("Changeling (Mordenkainen Presents: Monsters of the Multiverse)"))
                .isEqualTo("Changeling");
        assertThat(PdfValues.withoutBook("Glitchling (UA)")).isEqualTo("Glitchling (UA)");
        assertThat(PdfValues.withoutBook("High Elf")).isEqualTo("High Elf");
    }
}
