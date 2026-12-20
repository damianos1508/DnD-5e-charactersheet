package dev.charsheet.rules;

/** Warlock spell slots: all of the same level, regained on a short rest, separate from other spell slots. */
public record PactMagic(int slots, int slotLevel) {
}
