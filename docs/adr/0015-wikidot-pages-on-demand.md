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

## Consequences

- Tests use invented pages in `backend/app/src/test/resources/wikidot` and a small local HTTP server.
- The parsers depend on the site's HTML. If it changes, they answer empty and log what failed, and the sheet treats the entry as unknown.
- Race traits are recognised as bold names that end in a full stop. Subraces described on a race page, such as the Aasimar's, end up among its traits.
- The 2024 playtest is recognised by words in the source line. A playtest page that names its source differently would get through.
