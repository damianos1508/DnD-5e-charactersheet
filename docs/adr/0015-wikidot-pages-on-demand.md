# 15. Wikidot pages on demand, off by default

Date: 2026-12-21. Status: accepted, extended in the later parts of M5

## Context

The SRD lacks much that players use, such as the Hexblade, the Changeling or the spell Hex. dnd5e.wikidot.com has it, but its texts are not openly licensed and the site has no API. The project therefore requires:

- The adapter is off unless the configuration turns it on. There is no switch in the interface.
- Open5e comes first.
- At most one request per second, with our own User-Agent, and each page fetched once.
- Real Wikidot content never enters the repository, not even as test data.

## Decisions

**Switched on only by configuration.** `content.wikidot.enabled`, or `CONTENT_WIKIDOT_ENABLED=true` in `.env`, creates the client and the provider. Without it they do not exist, and the composite asks Open5e alone. The public demo (M6) keeps it off.

**Pages are fetched on demand and kept for good.** Mirroring everything on startup, as for Open5e, was rejected. It would take well over 1000 requests, more than 20 minutes at one per second, and it would copy far more unlicensed text than anyone uses. Instead:

- The list page of a type (for spells: `spells`) is fetched once when the type is first searched or looked up. Its names and page paths go into `content_cache` without text.
- A single page is fetched the first time its entry is needed, and stored with its HTML.
- A name the list does not contain causes no request.
- A listed page that is gone is stored empty, so it is not asked for again.
- A failed request is logged, and Wikidot is left alone for five minutes, so a site that is down does not make every lookup wait for a timeout. After that it is asked again.
- Lookups at the same time fetch a page only once.

Refreshing pages after some days was rejected as more requests for rare corrections.

**The cache keeps the page content, not converted objects.** As for Open5e (ADR 8), the parsers run on every read, so a parser fix needs no new download. Only `#page-content` is stored, not the site around it.

**Names from the list pages feed the search.** This lets the autocompletion suggest Hexblade or Changeling, while the page itself is fetched only when it is picked. A name both providers know is shown once, from Open5e.

**Unearthed Arcana is allowed and marked, the 2024 playtest is not.** UA entries carry "(UA)" in their name; the race list lacks it, so it is added from the page path (`-ua`). The attribution names the UA article, and the wizard says that it is playtest material. Pages whose source names the 2024 playtest ("One D&D", "Playtest", UA from 2022 to 2024) are ignored, because the project covers the 2014 rules only.

**Where a page has several versions, the player chooses.** Pages such as Changeling hold the Monsters of the Multiverse, Eberron and UA versions, one per top heading. When such a page is fetched, each version gets its own cache entry, such as "Changeling (Eberron - Rising from the Last War)", so the search offers it. The race without a version is read as its first version, and lists the versions as its subraces. The sheet then asks the player to pick one, and the wizard shows them as buttons, as for the subraces from Open5e. A separate endpoint that answers "pick a version" was rejected, because subraces already work this way.

**Background variants are left out for now.** Links such as Gladiator point to a section of the Entertainer page. They are skipped, and the player picks the main background.

**All classes the home page links to, from a fixed list.** The home page links classes, subclasses and many other pages (gifts, boons, sidekicks) without marking which is which. A fixed list of 18 class paths names the classes: the twelve SRD classes, so their subclasses can be found, and Artificer, Blood Hunter, Mystic, Rune Scribe and two Ranger variants. A class the site adds needs an entry in that list. Sidekicks are left out, because they have no hit die of their own. So is the Ambuscade Ranger from Unearthed Arcana, because it rolls 2d6 per level and the rules know one die per level.

**Class values come from the class page.** The hit die, saving throws, proficiencies and equipment are read from the "Class Features" part. The ability for multiclassing comes from the sentence "…13 or higher in order to multiclass…". "Intelligence and Strength or Dexterity" becomes two options: Intelligence with Strength, or Intelligence with Dexterity. Feature levels come from the "Features" column of the class table. The spell slots also come from that table:

| Table                                  | Progression                         |
| -------------------------------------- | ----------------------------------- |
| "Slot Level" column                    | pact magic                          |
| columns 1st to 9th                     | full caster                         |
| columns 1st to 5th, slots at level 1   | half caster, rounded up (Artificer) |
| columns 1st to 5th, slots from level 2 | half caster                         |
| columns 1st to 4th                     | third caster                        |

A class without "X is your spellcasting ability" casts no spells, even with such a table, for example the Rune Scribe prestige class. The rules engine now knows the rounded-up half caster: Tasha's Cauldron of Everything counts artificer levels halved and rounded up, also when multiclassing.

**A subclass that grants spellcasting makes its class a third caster.** Eldritch Knight and Arcane Trickster have a feature named "Spellcasting" with the sentence "Intelligence is your spellcasting ability". If such a subclass belongs to a class without spells, the sheet counts the class as a third caster with that ability. Subclass pact magic, such as the Blood Hunter's Profane Soul, is not counted.

**Subclass features take their level from the text.** Phrases such as "Starting at 6th level" or "When you reach 3rd level" give the level. A feature without one, such as the Hexblade's expanded spell list, comes with the subclass's first feature.

**SRD doubles and option lists are not subclasses.** The Wikidot pages of the twelve SRD subclasses (Champion, Fiend and so on) are skipped, because Open5e has them under a free licence. Pages under a class that list options, such as eldritch invocations or infusions, are no subclasses either.

**Two subclasses may share a name.** Subclasses of different classes can have the same name. The search shows the name once; the lookup takes the class into account and finds the right page.

**Content from outside the books is shown with its source.** Homebrew such as the Blood Hunter, and pages from other publishers, are not filtered out. The wizard names the source, as for the other Wikidot content.

## Consequences

- Tests use invented pages in `backend/app/src/test/resources/wikidot` and a small local HTTP server.
- The parsers depend on the site's HTML. If it changes, they answer empty and log what failed, and the sheet treats the entry as unknown.
- Race traits are recognised as bold names that end in a full stop. Subraces described on a race page, such as the Aasimar's, end up among its traits.
- The 2024 playtest is recognised by words in the source line. A playtest page that names its source differently would get through.
- The class list is fixed. A class the site adds later is not found until it is added to the list.
- The subclass search is not filtered by class. A subclass that does not belong to the chosen class is reported as unknown on the sheet. Changed by ADR 20: the search filters by the chosen class.
