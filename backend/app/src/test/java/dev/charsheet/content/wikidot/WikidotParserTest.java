package dev.charsheet.content.wikidot;

import static org.assertj.core.api.Assertions.assertThat;

import dev.charsheet.content.ContentType;
import dev.charsheet.content.cache.CachedEntry;
import java.time.Instant;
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
