package dev.charsheet.content;

import static java.util.regex.Pattern.CASE_INSENSITIVE;
import static java.util.stream.Collectors.joining;

import com.fasterxml.jackson.annotation.JsonProperty;
import dev.charsheet.rules.Ability;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * A race with its subrace already merged in, so a high elf carries the elf's speed and traits. Speed is in feet.
 * {@code abilityIncreases} holds only the fixed ones; a choice such as the half-elf's is in {@link #chosenIncreases()}.
 */
public record Race(
        String name,
        int speed,
        Map<Ability, Integer> abilityIncreases,
        List<Trait> traits,
        List<String> subraces,
        Attribution attribution) {

    private static final Pattern CHOICE = Pattern.compile("\\b(choice|choose|either|different)\\b", CASE_INSENSITIVE);

    public Race {
        abilityIncreases = Map.copyOf(abilityIncreases);
        traits = List.copyOf(traits);
        subraces = List.copyOf(subraces);
    }

    /** The rule that lets the player choose ability score increases; empty if all of them are fixed. */
    @JsonProperty
    public String chosenIncreases() {
        return traits.stream()
                .filter(trait -> trait.name().equals("Ability Score Increase"))
                .map(Trait::description)
                .filter(CHOICE.asPredicate())
                .collect(joining("\n"));
    }
}
