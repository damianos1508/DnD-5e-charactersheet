package dev.charsheet.content.wikidot;

import static org.assertj.core.api.Assertions.assertThat;

import dev.charsheet.content.ClassDetails;
import dev.charsheet.content.ContentType;
import dev.charsheet.content.Feature;
import dev.charsheet.content.cache.CachedEntry;
import dev.charsheet.rules.Ability;
import dev.charsheet.rules.CharacterClass.Progression;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Page variants the integration test does not cover, in invented HTML. */
class WikidotParserTest {

    private static final CachedEntry ENTRY = new CachedEntry("wikidot", ContentType.SPELL, "spell:quiet-bell",
            "Quiet Bell", "{}", "", Instant.EPOCH);

    @Test
    void readsCantripsAndRituals() {
        assertThat(WikidotParser.spell(ENTRY, page("<p><em>Abjuration cantrip</em></p>"))).hasValueSatisfying(spell -> {
            assertThat(spell.level()).isZero();
            assertThat(spell.school()).isEqualTo("Abjuration");
            assertThat(spell.ritual()).isFalse();
            assertThat(spell.concentration()).isFalse();
            assertThat(spell.attribution().licenseNote()).startsWith("Invented Almanac, via");
        });
        assertThat(WikidotParser.spell(ENTRY, page("<p><em>3rd-level divination (ritual)</em></p>")))
                .hasValueSatisfying(spell -> {
                    assertThat(spell.level()).isEqualTo(3);
                    assertThat(spell.ritual()).isTrue();
                });
    }

    @Test
    void refusesPagesThatAreNoSpells() {
        assertThat(WikidotParser.spell(ENTRY, "")).isEmpty();
        assertThat(WikidotParser.spell(ENTRY, page("<p><em>A curious trinket</em></p>"))).isEmpty();
        assertThat(WikidotParser.spell(ENTRY, "<p>Source: Invented Almanac</p><p><em>Evocation cantrip</em></p>"))
                .isEmpty();
    }

    @Test
    void refusesRacesAndBackgroundsItCannotRead() {
        String race = "<h1>Codex of Testing</h1>"
                + "<ul><li><strong>Speed.</strong> Your walking speed is 30 feet.</li></ul>"
                + "<h1>Unearthed Arcana</h1><p>Source: Playtest Invented</p>"
                + "<ul><li><strong>Speed.</strong> Your walking speed is 30 feet.</li></ul>";
        assertThat(WikidotParser.race(ENTRY, race, "Codex of Testing")).isPresent();
        assertThat(WikidotParser.race(ENTRY, race, "Unearthed Arcana")).isEmpty();
        assertThat(WikidotParser.race(ENTRY, race, "A Book Not On The Page")).isEmpty();
        assertThat(WikidotParser.background(ENTRY, "<p>Source: Codex of Testing</p><p>Only a description.</p>"))
                .isEmpty();
    }

    @Test
    void readsSpellcastingSubclassesAndFeaturesUnderSecondLevelHeadings() {
        String thirdCaster = "<p>Source: Codex of Testing</p><h3>Spellcasting</h3>"
                + "<p>When you reach 3rd level, you cast invented spells.</p>"
                + "<p>Intelligence is your spellcasting ability for these spells.</p><h3>Spell Bond</h3><p>A bond.</p>";
        assertThat(WikidotParser.subclass(ENTRY, thirdCaster, "Fighter")).hasValueSatisfying(subclass -> {
            assertThat(subclass.spellcastingAbility()).contains(Ability.INTELLIGENCE);
            assertThat(subclass.features()).extracting(Feature::levels).containsExactly(List.of(3), List.of(3));
        });
        String secondLevelHeadings = "<h2>Calm Aura</h2><p>Upon reaching 6th level, all is calm.</p>";
        assertThat(WikidotParser.subclass(ENTRY, secondLevelHeadings, "Mystic"))
                .hasValueSatisfying(subclass -> assertThat(subclass.features()).singleElement()
                        .satisfies(feature -> assertThat(feature.levels()).containsExactly(6)));
        assertThat(WikidotParser.subclass(ENTRY, "<p>Only a description.</p>", "Mystic")).isEmpty();
        assertThat(WikidotParser.subclass(ENTRY, "<p>Source: One D&amp;D Playtest</p>" + secondLevelHeadings, "Mystic"))
                .isEmpty();
        // Without any level in the text the features keep none, and the PDF leaves them out.
        assertThat(WikidotParser.subclass(ENTRY, "<h3>Odd Gift</h3><p>No level here.</p>", "Mystic"))
                .hasValueSatisfying(subclass -> assertThat(subclass.features().getFirst().levels()).isEmpty());
    }

    @Test
    void readsHowAClassGainsSpellSlotsAndRefusesOneWithoutHitDie() {
        assertThat(classPage("<th>Spell Slots</th><th>Slot Level</th>", "<td>1</td><td>1st</td>"))
                .hasValueSatisfying(details -> assertThat(details.characterClass().progression())
                        .isEqualTo(Progression.PACT));
        String nine = "<th>1st</th><th>2nd</th><th>3rd</th><th>4th</th><th>5th</th><th>6th</th><th>7th</th>"
                + "<th>8th</th><th>9th</th>";
        assertThat(classPage(nine, "<td>2</td>" + "<td>-</td>".repeat(8)))
                .hasValueSatisfying(details -> assertThat(details.characterClass().progression())
                        .isEqualTo(Progression.FULL));
        assertThat(classPage("<th>1st</th><th>2nd</th><th>3rd</th><th>4th</th><th>5th</th>", "<td>-</td>".repeat(5)))
                .hasValueSatisfying(details -> assertThat(details.characterClass().progression())
                        .isEqualTo(Progression.HALF));
        assertThat(classPage("", "").map(details -> details.characterClass().progression()))
                .contains(Progression.NONE);
        assertThat(WikidotParser.characterClass(ENTRY, "<table><tr><th>Level</th><th>Features</th></tr></table>"
                + "<p><strong>Saving Throws:</strong> Strength</p>")).isEmpty();
    }

    @Test
    void readsAClassWithoutSpellsSavesOrMulticlassRuleAndRefusesHitDiceTheRulesDoNotKnow() {
        String prestige = """
                <p>Source: Codex of Testing</p>
                <table><tr><th>Level</th><th>Features</th><th>1st</th><th>2nd</th><th>3rd</th></tr>
                <tr><td>1st</td><td>Rune Craft</td><td>1</td><td>-</td><td>-</td></tr></table>
                <p><strong>Hit Dice:</strong> 1d8 per level</p>
                <p><strong>Saving Throws:</strong> None</p>
                <h3>Rune Craft</h3><p>You carve runes.</p>
                """;
        assertThat(WikidotParser.characterClass(ENTRY, prestige)).hasValueSatisfying(details -> {
            assertThat(details.characterClass().progression()).isEqualTo(Progression.NONE);
            assertThat(details.characterClass().spellcastingAbility()).isEmpty();
            assertThat(details.characterClass().multiclassRequirement()).isEmpty();
            assertThat(details.savingThrows()).isEmpty();
            assertThat(details.equipment()).isEmpty();
            assertThat(details.features()).extracting(Feature::levels).containsExactly(List.of(1));
            assertThat(details.attribution().licenseNote()).startsWith("Codex of Testing, via");
        });
        assertThat(WikidotParser.characterClass(ENTRY, prestige.replace("1d8", "1d7"))).isEmpty();
        assertThat(WikidotParser.characterClass(ENTRY, prestige.replace("1d8", "2d6"))).isEmpty();
        assertThat(WikidotParser.characterClass(ENTRY, prestige.replace("Codex of Testing", "Unearthed Arcana 2023")))
                .isEmpty();
    }

    private static Optional<ClassDetails> classPage(String slotHeaders, String slotCells) {
        return WikidotParser.characterClass(ENTRY, """
                <table><tr><th>Level</th><th>Features</th>%s</tr><tr><td>1st</td><td>Knack</td>%s</tr></table>
                <p><strong>Hit Dice:</strong> 1d6 per level</p>
                <p><strong>Saving Throws:</strong> Wisdom, Charisma</p>
                <h3>Knack</h3><p>Wisdom is your spellcasting ability.</p>
                """.formatted(slotHeaders, slotCells));
    }

    private static String page(String kind) {
        return """
                <p>Source: Invented Almanac</p>
                %s
                <p><strong>Casting Time:</strong> 1 action<br /><strong>Range:</strong> Touch<br />
                <strong>Components:</strong> V<br /><strong>Duration:</strong> 1 hour</p>
                <p>An invented bell rings without a sound.</p>
                """.formatted(kind);
    }
}
