package dev.charsheet.character;

import java.math.BigDecimal;

/** {@code weight} per piece in pounds; empty means the weight of the content item. */
public record InventoryLine(ContentRef item, BigDecimal weight, int quantity, boolean attuned) {

    private static final int MAX_SCALE = 100;

    public InventoryLine {
        // 1e600000000 is short to send, but adding to it writes out every zero and keeps the server busy for minutes.
        if (weight != null && (weight.scale() > MAX_SCALE || weight.scale() < -MAX_SCALE)) {
            throw new IllegalArgumentException("Weight out of range");
        }
    }
}
