# 13. Feature effects from a small hand table

Date: 2026-12-21. Status: accepted

## Context

A test run of the sheet before accepting M3 gave wrong numbers for common characters:

- A barbarian had armor class 12 instead of 15.
- A monk had 13 instead of 16.
- A hill dwarf lacked 2 hit points.
- A dwarf in chain mail lost 10 feet of speed.

The features behind these numbers reach us from Open5e only as prose ("While you are not wearing any armor, your Armor Class equals 10 + your Dexterity modifier + your Constitution modifier"). The rules engine already has the building blocks: armor class formulas, where the best one applies without armor (ADR 0006), and modifiers.

## Decision

**A hand table in the app layer turns a few SRD features into those building blocks.** `FeatureEffects` knows these features and nothing else:

| Feature | Effect |
| --- | --- |
| Unarmored Defense (Barbarian) | AC 10 + DEX + CON |
| Unarmored Defense (Monk) | AC 10 + DEX + WIS, only without a shield |
| Draconic Resilience (Sorcerer) | AC 13 + DEX, and +1 HP per sorcerer level |
| Unarmored Movement (Monk 2+) | +10 to +30 ft speed, only without armor or shield |
| Fast Movement (Barbarian 5+) | +10 ft speed, not in heavy armor |
| Dwarven Toughness (Hill Dwarf) | +1 HP per character level |
| Dwarf speed | Heavy armor does not slow them |

A barbarian and monk has only the Unarmored Defense of the class listed first, because the rules do not let a character gain it twice.

These are the SRD features whose numbers a player of these classes and races expects on the sheet, and the ones the test run missed. The table sits in the app, not in the rules module, because it names content; the rules module only knows formulas and modifiers.

Rejected:

- **Reading the effects from the text.** The wording differs from feature to feature, so a parser would be guessing.
- **Leaving everything to manual modifiers.** A new player would not know that an unarmored barbarian needs one.

**Choices that count for nothing become warnings.** The sheet still calculates, but it names the gap:

- a race that has subraces but no subrace chosen ("Dwarf has subraces, choose one of them: Hill Dwarf");
- a subclass the content does not know;
- current hit points above the maximum;
- an ability score above 30 after increases;
- expertise in a skill without proficiency in it;
- armor or a shield without proficiency (ADR 20).

**A class listed twice is an error,** because its levels belong in one line. So are numbers no character can have: negative experience points, negative current or temporary hit points, and more than three successes or failures on death saves.

## Consequences

- Every other feature is still counted by hand through a manual modifier. This includes Fighting Style Defense, the Monk's Martial Arts die and magic items.
- A new feature needs a line in `FeatureEffects` and a test in `FeatureEffectsTest`.
- Content from another provider must use the SRD names, or the table does not match it.
