package dev.charsheet.content;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class CompositeContentProviderTest {

    private final ContentProvider open5e = mock(ContentProvider.class);
    private final ContentProvider wikidot = mock(ContentProvider.class);
    private final ContentProvider composite = new CompositeContentProvider(List.of(open5e, wikidot));

    @Test
    void earlierProvidersWinAndLaterOnesAreOnlyAskedWhenNeeded() {
        var spell = mock(Spell.class);
        when(open5e.findSpell("Bless")).thenReturn(Optional.of(spell));

        assertThat(composite.findSpell("Bless")).containsSame(spell);
        verifyNoInteractions(wikidot);
    }

    @Test
    void fallsBackToLaterProviders() {
        var race = mock(Race.class);
        when(open5e.findRace("Tabaxi")).thenReturn(Optional.empty());
        when(wikidot.findRace("Tabaxi")).thenReturn(Optional.of(race));

        assertThat(composite.findRace("Tabaxi")).containsSame(race);
        assertThat(composite.findClass("Artificer")).isEmpty();
        assertThat(composite.findSubclass("Warlock", "Hexblade")).isEmpty();
        assertThat(composite.findBackground("Sage")).isEmpty();
        assertThat(composite.findItem("Rope")).isEmpty();
    }

    @Test
    void mergesSearchResultsWithoutDuplicateNames() {
        when(open5e.search("fire", ContentType.SPELL)).thenReturn(List.of(hit("Fire Bolt", "open5e")));
        when(wikidot.search("fire", ContentType.SPELL))
                .thenReturn(List.of(hit("fire bolt", "wikidot"), hit("Firebolt Storm", "wikidot")));

        assertThat(composite.search("fire", ContentType.SPELL))
                .containsExactly(hit("Fire Bolt", "open5e"), hit("Firebolt Storm", "wikidot"));
    }

    private static SearchHit hit(String name, String source) {
        return new SearchHit(ContentType.SPELL, name, new Attribution(source, "", Instant.EPOCH));
    }
}
