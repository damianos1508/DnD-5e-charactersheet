package dev.charsheet.rules;

import java.math.BigDecimal;

/**
 * One line of the inventory. {@code weight} is per piece in pounds; it is exact because the rules use fractions such
 * as 1/50 lb per coin, which a {@code double} cannot hold.
 */
public record InventoryItem(String name, BigDecimal weight, int quantity) {

    public InventoryItem {
        if (weight.signum() < 0 || quantity < 0) {
            throw new IllegalArgumentException("Invalid inventory line: %s, %s lb, %d pieces"
                    .formatted(name, weight, quantity));
        }
    }
}
