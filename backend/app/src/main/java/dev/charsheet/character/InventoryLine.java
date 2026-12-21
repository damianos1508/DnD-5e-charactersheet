package dev.charsheet.character;

import java.math.BigDecimal;

/** {@code weight} per piece in pounds; empty means the weight of the content item. */
public record InventoryLine(ContentRef item, BigDecimal weight, int quantity, boolean attuned) {
}
