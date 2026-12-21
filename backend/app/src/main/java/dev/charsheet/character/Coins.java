package dev.charsheet.character;

public record Coins(int copper, int silver, int electrum, int gold, int platinum) {

    static final Coins NONE = new Coins(0, 0, 0, 0, 0);

    /** All coins weigh the same, so only their number matters for the load. */
    int count() {
        return copper + silver + electrum + gold + platinum;
    }
}
