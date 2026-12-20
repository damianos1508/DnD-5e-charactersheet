package dev.charsheet.content;

import dev.charsheet.rules.Armor;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

/** Equipment of any kind. Weight is in pounds, cost in gold pieces. */
public record Item(
        String name,
        String category,
        BigDecimal weight,
        BigDecimal cost,
        String description,
        Optional<Armor> armor,
        Optional<Weapon> weapon,
        Attribution attribution) {

    /** {@code properties} as the sheet lists them, for example "Thrown (range 20/60)". */
    public record Weapon(String damageDice, String damageType, boolean martial, List<String> properties) {

        public Weapon {
            properties = List.copyOf(properties);
        }
    }
}
