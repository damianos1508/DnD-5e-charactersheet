# 27. A change elsewhere is not overwritten

Date: 2026-12-22. Status: accepted, replaces the note on two tabs in ADR 10

## Context

A sheet saves itself as a whole. With the same character open in two tabs, or on a phone and a laptop, the one that saved last silently undid what the other had changed.

## Decisions

**The server refuses a change to an old version.** Loading a character also returns when it was last changed, and saving sends that time along. If the stored character is newer, nothing is stored and the answer is `412`. The time was there already, so no counter is needed. It travels in a header of its own, `Character-Version`: Caddy rewrites an `ETag` when it compresses an answer.

**The player decides.** The sheet says that the character was changed elsewhere, and saves nothing until the player keeps this version or takes the other. Only offering the other one was rejected because it always loses what was typed here. Merging both field by field was rejected as well: much more code, and error-prone for lists such as the inventory.

**A sheet catches up when the player comes back to it.** If nothing in it is unsaved, it shows what was saved elsewhere meanwhile. So the question only comes up when both are edited at nearly the same time.

**A sheet does not collide with itself.** It sends a random text of its own, and the server accepts another change from the sheet that saved last. Otherwise a second change would be refused if it is sent before the answer to the first arrives, such as when the tab is closed, or if that answer gets lost.

## Consequences

- The question does not show what differs. The player has to look at the other tab or device.
- A change made in the last moment before leaving a sheet can be refused when nobody is there to be asked. Then the version from elsewhere stays.
- Guests are protected the same way between the tabs of their browser.
