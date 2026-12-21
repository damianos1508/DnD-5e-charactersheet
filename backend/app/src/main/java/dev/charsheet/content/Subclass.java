package dev.charsheet.content;

import dev.charsheet.rules.Ability;
import java.util.List;
import java.util.Optional;

/**
 * A subclass of a class.
 *
 * @param spellcastingAbility present if the subclass grants spellcasting, which makes its class a third caster, as
 *     the Eldritch Knight does for the fighter
 */
public record Subclass(
        String name,
        String className,
        List<Feature> features,
        Optional<Ability> spellcastingAbility,
        Attribution attribution) {

    public Subclass {
        features = List.copyOf(features);
    }
}
