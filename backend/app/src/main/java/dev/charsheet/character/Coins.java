package dev.charsheet.character;

public record Coins(int copper, int silver, int electrum, int gold, int platinum) {

    static final Coins NONE = new Coins(0, 0, 0, 0, 0);

    /** All coins weigh the same, so only their number matters for the load. */
    int count() {
        long count = 0;
        for (int coins : new int[] {copper, silver, electrum, gold, platinum}) {
            if (coins < 0) {
                throw new IllegalArgumentException("Coins cannot be negative");
            }
            count += coins;
        }
        if (count > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Too many coins: " + count);
        }
        return (int) count;
    }
}
