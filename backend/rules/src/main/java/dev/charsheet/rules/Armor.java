package dev.charsheet.rules;

/** The armor a character wears. A shield is not armor but a modifier on {@link Stat#ARMOR_CLASS}. */
public record Armor(
        Source source, Category category, int baseArmorClass, int strengthRequirement, boolean stealthDisadvantage) {

    public enum Category {
        LIGHT, MEDIUM, HEAVY
    }
}
