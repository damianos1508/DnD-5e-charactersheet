# 18. Read the sheet offline

Date: 2026-12-21. Status: accepted

## Context

M7 makes the app a PWA: installable, and readable offline. At the table the connection may drop, or the server may be down for a deploy. Every value on the sheet is calculated by the server (ADR 9), so a stored character alone shows no values.

## Decisions

**Offline means read only.** Without the server the sheet shows the last values it had, and every control is disabled except the derived values, whose explanation still opens. Rejected: editing offline and saving later. That needs a queue of changes and a rule for conflicts with changes from another device, and the sheet would show stale values for every change.

**Every character of the player is kept, with its values.** When the list loads, a copy of each listed character is kept in the browser: the document and the calculated sheet. Only characters whose `updatedAt` changed are fetched again; copies of characters no longer listed are deleted. The sheet also updates the copy after each calculation. Rejected: only the characters opened before. Less traffic, but a character not opened on this device would be missing at the table.

**The copies are kept in the Cache API.** Cache Storage holds JSON responses under paths like `/offline/character/<id>`, with no new dependency. The copies are deleted when the player logs out, and when someone else logs in on the same browser. `GET /api/me` returns the account's ID for this, because Discord's display names are not unique. Rejected: IndexedDB, which needs either a library or a lot of code for the same lookup by key; localStorage, which is small and already holds the guests' characters.

**The server counts as unreachable** when a request fails without an answer, or answers 502, 503 or 504, which Caddy sends while the app is down. Any other answer, 401 included, means the server is there. The pages then read the copies, and the sheet becomes read only. A Retry button, or the browser's `online` event, ends it.

**A service worker keeps the app itself.** It uses SvelteKit's built-in support, with no Workbox. On install it keeps the build, the static files and the start page. Pages are asked from the server first, and only without an answer is the kept start page used, so a new version shows at once. The API, the login and the logout never pass through it. The code files are answered from the cache, because their names change with each build. A new version takes over once every tab of the old one is closed.

**Icons are drawn from the app's own D20 logo.** 192 and 512 pixels, and a maskable one with room around the die, amber on the dark background.

## Consequences

- A player who never opened the list on a device has nothing to read there offline.
- Offline, the sheet shows the values of the last calculation, even if the rules on the server changed since.
- The PDF export, the search and creating characters need the server.
- On a shared computer, the copies stay until the player logs out.
- The Cache API exists on HTTPS and localhost only. Over plain HTTP on another address, the app works but keeps no copies.
