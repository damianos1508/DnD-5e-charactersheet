package dev.charsheet.content;

import dev.charsheet.rules.Ability;
import java.util.List;
import java.util.Map;

/**
 * A race with its subrace already merged in, so a high elf carries the elf's speed and traits. Speed is in feet.
 * {@code abilityIncreases} holds only fixed increases; choices such as the half-elf's are described in the traits.
 */
public record Race(
        String name,
        int speed,
        Map<Ability, Integer> abilityIncreases,
        List<Trait> traits,
        List<String> subraces,
        Attribution attribution) {

    public Race {
        abilityIncreases = Map.copyOf(abilityIncreases);
        traits = List.copyOf(traits);
        subraces = List.copyOf(subraces);
    }
}
