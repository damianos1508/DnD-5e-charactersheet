package dev.charsheet.character;

import dev.charsheet.rules.Ability;
import dev.charsheet.rules.DerivedValue;
import dev.charsheet.rules.Origin;
import dev.charsheet.rules.Rule;
import dev.charsheet.rules.Source;
import java.util.List;
import java.util.Locale;

/** A derived value as the frontend shows it: total plus the parts for the explanation tooltip. */
public record Value(int total, List<Part> parts, boolean advantage, boolean disadvantage) {

    public record Part(String label, int value) {
    }

    static Value of(DerivedValue value) {
        return new Value(value.total(),
                value.parts().stream().map(part -> new Part(label(part.origin()), part.value())).toList(),
                value.advantage(), value.disadvantage());
    }

    static String label(Origin origin) {
        return switch (origin) {
            case Ability ability -> title(ability);
            case Source source -> source.name();
            case Rule rule -> switch (rule) {
                case BASE -> "Base";
                case PROFICIENCY_BONUS -> "Proficiency bonus";
                case EXPERTISE -> "Expertise";
                case JACK_OF_ALL_TRADES -> "Jack of All Trades";
                case MINIMUM_PER_LEVEL -> "At least 1 per level";
                case ADVANTAGE -> "Advantage";
                case DISADVANTAGE -> "Disadvantage";
            };
        };
    }

    static String title(Ability ability) {
        String name = ability.name();
        return name.charAt(0) + name.substring(1).toLowerCase(Locale.ROOT);
    }
}
