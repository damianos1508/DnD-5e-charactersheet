package dev.charsheet.rules;

import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNoException;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class InventoryItemTest {

    @Test
    void acceptsWeightlessAndUsedUpItems() {
        assertThatNoException().isThrownBy(() -> new InventoryItem("Candle", BigDecimal.ZERO, 0));
    }

    @Test
    void rejectsNegativeValues() {
        assertThatIllegalArgumentException().as("weight")
                .isThrownBy(() -> new InventoryItem("Rope", new BigDecimal("-1"), 1));
        assertThatIllegalArgumentException().as("quantity")
                .isThrownBy(() -> new InventoryItem("Rope", BigDecimal.TEN, -1));
    }
}
