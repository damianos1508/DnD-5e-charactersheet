package dev.charsheet.character;

/** Points to content by name. {@code source} is the provider it was picked from, empty for the player's own items. */
public record ContentRef(String name, String source) {
}
