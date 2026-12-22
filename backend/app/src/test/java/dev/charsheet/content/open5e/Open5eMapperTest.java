package dev.charsheet.content.open5e;

import static dev.charsheet.rules.Ability.CHARISMA;
import static dev.charsheet.rules.Ability.DEXTERITY;
import static dev.charsheet.rules.Ability.INTELLIGENCE;
import static dev.charsheet.rules.Ability.STRENGTH;
import static dev.charsheet.rules.Ability.WISDOM;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import dev.charsheet.content.Attribution;
import dev.charsheet.content.ContentType;
import dev.charsheet.content.Feature;
import dev.charsheet.content.Race;
import dev.charsheet.content.cache.CachedEntry;
import dev.charsheet.rules.Ability;
import dev.charsheet.rules.Armor;
import dev.charsheet.rules.CharacterClass;
import dev.charsheet.rules.CharacterClass.Progression;
import dev.charsheet.rules.Source;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;

class Open5eMapperTest {

    @Test
    void subraceInheritsSpeedTraitsAndIncreasesOfItsRace() {
        Race highElf = race("High Elf");

        assertThat(highElf.speed()).isEqualTo(30);
        assertThat(highElf.abilityIncreases()).isEqualTo(Map.of(DEXTERITY, 2, INTELLIGENCE, 1));
        assertThat(highElf.traits()).extracting("name").contains("Keen Senses", "Cantrip");
        assertThat(highElf.subraces()).isEmpty();
        assertThat(race("Elf").subraces()).containsExactly("High Elf");
        assertThat(highElf.attribution())
                .isEqualTo(new Attribution(Open5eProvider.ID, Open5eProvider.LICENSE_NOTE, Fixtures.FETCHED_AT));
    }

    @Test
    void readsIncreasesForAllAbilitiesButLeavesChoicesToThePlayer() {
        assertThat(race("Human").abilityIncreases())
                .isEqualTo(Arrays.stream(Ability.values()).collect(Collectors.toMap(Function.identity(), a -> 1)));
        assertThat(race("Half-Elf").abilityIncreases()).isEqualTo(Map.of(CHARISMA, 2));
        assertThat(race("Half-Elf").chosenIncreases()).contains("two other ability scores of your choice");
        assertThat(race("Human").chosenIncreases()).isEmpty();
    }

    @Test
    void completesClassesWithSpellcastingAndMulticlassData() {
        var warlock = Open5eMapper.classDetails(entry("classes", ContentType.CLASS, "Warlock"));
        var paladin = Open5eMapper.classDetails(entry("classes", ContentType.CLASS, "Paladin"));
        var fighter = Open5eMapper.classDetails(entry("classes", ContentType.CLASS, "Fighter"));

        assertThat(warlock.characterClass()).isEqualTo(new CharacterClass(
                "Warlock", 8, Optional.of(CHARISMA), Progression.PACT, List.of(Set.of(CHARISMA))));
        assertThat(warlock.savingThrows()).containsExactlyInAnyOrder(WISDOM, CHARISMA);
        assertThat(warlock.features()).extracting(Feature::name)
                .containsExactly("Otherworldly Patron", "Pact Magic", "Eldritch Invocations");
        assertThat(warlock.proficiencies()).startsWith("**Armor:** Light armor").contains("Choose two skills");
        assertThat(warlock.equipment()).contains("light crossbow");
        assertThat(paladin.equipment()).isEmpty();
        assertThat(paladin.characterClass().progression()).isEqualTo(Progression.HALF);
        assertThat(paladin.characterClass().multiclassRequirement()).containsExactly(Set.of(STRENGTH, CHARISMA));
        assertThat(fighter.characterClass().spellcastingAbility()).isEmpty();
    }

    @Test
    void refusesClassesWithoutSupplementData() {
        CachedEntry warlock = entry("classes", ContentType.CLASS, "Warlock");
        var renamed = new CachedEntry(warlock.source(), warlock.type(), warlock.key(), "Witch", warlock.payload(),
                warlock.licenseNote(), warlock.fetchedAt());

        assertThatIllegalStateException().isThrownBy(() -> Open5eMapper.classDetails(renamed))
                .withMessageContaining("Witch");
    }

    @Test
    void mapsSubclassBackgroundAndSpells() {
        assertThat(Open5eMapper.subclass(entry("classes", ContentType.SUBCLASS, "The Fiend")).className())
                .isEqualTo("Warlock");
        assertThat(Open5eMapper.background(entry("backgrounds", ContentType.BACKGROUND, "Acolyte")).benefits())
                .extracting("name").contains("Shelter of the Faithful");

        var bless = Open5eMapper.spell(entry("spells", ContentType.SPELL, "Bless"));
        var eldritchBlast = Open5eMapper.spell(entry("spells", ContentType.SPELL, "Eldritch Blast"));
        assertThat(bless.level()).isEqualTo(1);
        assertThat(bless.components()).startsWith("V, S, M (");
        assertThat(bless.concentration()).isTrue();
        assertThat(eldritchBlast.level()).isZero();
        assertThat(eldritchBlast.components()).isEqualTo("V, S");
        assertThat(eldritchBlast.classes()).containsExactly("Warlock");
    }

    @Test
    void writesCastingTimeAndDurationLikeTheBooks() {
        CachedEntry bless = entry("spells", ContentType.SPELL, "Bless");
        assertThat(Open5eMapper.spell(bless).castingTime()).isEqualTo("1 action");
        assertThat(Open5eMapper.spell(bless).duration()).isEqualTo("Concentration, up to 1 minute");
        assertThat(Open5eMapper.spell(entry("spells", ContentType.SPELL, "Eldritch Blast")).duration())
                .isEqualTo("instantaneous");

        assertThat(castingTime(bless, "bonus-action", "null")).isEqualTo("1 bonus action");
        assertThat(castingTime(bless, "1minute", "null")).isEqualTo("1 minute");
        assertThat(castingTime(bless, "10minutes", "null")).isEqualTo("10 minutes");
        assertThat(castingTime(bless, "reaction", "\"which you take when you are hit\""))
                .isEqualTo("1 reaction, which you take when you are hit");
    }

    private static String castingTime(CachedEntry spell, String time, String reactionCondition) {
        String payload = spell.payload()
                .replaceFirst("\"casting_time\":\\s*\"action\"", "\"casting_time\": \"" + time + "\"")
                .replaceFirst("\"reaction_condition\":\\s*null", "\"reaction_condition\": " + reactionCondition);
        return Open5eMapper.spell(new CachedEntry(spell.source(), spell.type(), spell.key(), spell.name(), payload,
                spell.licenseNote(), spell.fetchedAt())).castingTime();
    }

    @Test
    void mapsArmorWeaponsAndPlainItems() {
        var chainShirt = Open5eMapper.item(entry("items", ContentType.ITEM, "Chain Shirt"));
        var spear = Open5eMapper.item(entry("items", ContentType.ITEM, "Spear"));
        var shield = Open5eMapper.item(entry("items", ContentType.ITEM, "Shield"));

        assertThat(chainShirt.weight()).isEqualByComparingTo("20");
        assertThat(chainShirt.armor()).contains(new Armor(
                new Source(Source.Type.ITEM, "Chain Shirt"), Armor.Category.MEDIUM, 13, 0, false));
        assertThat(spear.weapon()).hasValueSatisfying(weapon -> {
            assertThat(weapon.martial()).isFalse();
            assertThat(weapon.properties()).containsExactly("Thrown (range 20/60)", "Versatile (1d8)");
        });
        assertThat(shield.cost()).isEqualByComparingTo(BigDecimal.TEN);
        assertThat(shield.armor()).isEmpty();
        assertThat(shield.weapon()).isEmpty();
    }

    private static Race race(String name) {
        return Open5eMapper.race(entry("species", ContentType.RACE, name),
                key -> Fixtures.byKey("species", ContentType.RACE, key), Fixtures.all("species", ContentType.RACE));
    }

    private static CachedEntry entry(String endpoint, ContentType type, String name) {
        return Fixtures.entry(endpoint, type, name);
    }
}
