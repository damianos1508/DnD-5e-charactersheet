# 16. Login with Discord, and guests

Date: 2026-12-21. Status: accepted

## Context

M6 brings the public demo. The project requires a login with Discord, and every player sees only their own characters. ADR 9 left the login and a limit on document size for this milestone. Visitors without a Discord account should still be able to try the app.

## Decisions

**Spring Security's OAuth2 login with a session cookie.** Discord is set up as an OAuth2 provider. After the login, the server keeps the player in the HTTP session, and the browser holds only the HttpOnly session cookie. Two alternatives were rejected:

- An own JWT that the frontend sends along: JavaScript could read the token, and expiry and renewal would have to be built.
- Sessions in PostgreSQL with Spring Session: they would survive a restart, at the cost of one more dependency and table. As it is, players log in again after a deploy.

**Only the Discord user ID is stored.** The owner of a character is `discord:` and the user ID. The login asks for the scope `identify` only, so no email address. The display name comes from Discord with the login and stays in the session.

**Someone else's character answers 404.** Every query filters by owner, so another player's character looks like no character at all.

**CSRF protection in Spring's SPA mode.** Because the session is a cookie, another site could send requests with it. Writing requests therefore carry a token: Spring Security puts it into the readable cookie `XSRF-TOKEN`, and the frontend sends it back in the header `X-XSRF-TOKEN`. `GET /api/me` hands the cookie out, because the frontend asks there first. The session cookie is `SameSite=Lax`, so it comes along when Discord redirects back after the login.

**The login can be switched off for development.** Without `DISCORD_CLIENT_ID` there is no login, and every character belongs to the owner `local`. Characters stored before M6 belong to it too. Keeping the login always on was rejected: one security path, but every development machine would need a Discord application. The risk: a server without the variable runs without a login. The app logs a warning on start, and the production setup refuses to start without it. Without a login, the app also answers only the computer it runs on: it listens on 127.0.0.1 alone, in Docker by the port the Compose file binds there, and refuses every name but `localhost` and the loopback addresses, because another site could point its own name at 127.0.0.1 and then read and change the characters. The private setup of ADR 17 uses this mode too, and only the computer it runs on can reach it.

**Guests use everything, with their characters kept in the browser.** Without a login the wizard, the calculation and the search work, and characters are kept in the browser's storage. When a guest logs in, the characters in the browser move into the account automatically. One the server refuses, for a number out of range or because the account is full, stays in the browser and does not hold up the others. Several tabs opened after the login take turns, so that no character arrives twice. Rejected:

- Only a start page with the login: visitors without Discord would see nothing.
- A read-only sample character: less to try, and a sample to maintain.
- A button to adopt the characters after the login: safer on a shared computer, but one more step.

**Request bodies are limited to 64 KB.** A character document has a few kilobytes; a test character with three classes has 1.4 KB. Larger bodies are refused with 413 before they are read, bodies without a stated length with 411. The limit also protects the calculation, which guests can call. Size alone is not enough for that: a weight such as `1e600000000` is short, but adding to it takes minutes, so weights with more than 100 zeros or decimal places are refused. So are more than 200 inventory lines or 20 classes, because each may ask the database: 2,000 lines took almost four seconds.

**An account holds up to 100 characters.** Anyone with a Discord account can log in, and without a limit one account stored about 40 GB per hour in a test. The next character is refused with 409, and the page says that the account is full; changing and deleting still work. Without a login there is no limit, because the only player owns the computer. Rejected: 30 characters, which someone who collects drafts could reach.

**A started login lasts 10 minutes, a finished one 12 hours.** Starting a login creates a session, and everyone can do that without an account. Until now each of them took memory for 12 hours. Rejected: 5 minutes, short for finding a password and a second factor, and 30 minutes, which keeps three times as many.

**The app does not limit requests per second.** The README says so and advises protection in front of the server. Rejected:

- A counter per address in the app: a group at one table shares an address, and so a limit.
- Caddy with a module for it: an own image of Caddy to build and keep up to date.

## Consequences

- The API answers 401 instead of redirecting to a login page; the frontend offers the login itself.
- After a restart or deploy, players log in again. After the login, a session lasts 12 hours without a request, long enough for a game evening. A refused request starts no session. When the session is gone, the sheet says "Not saved" with a link to log in again; it never falls back to the browser storage, which would split the player's characters. The creation steps and the list say so too, and open the login in a new tab, so that nothing entered is lost.
- Guests lose their characters with the browser's data. On a shared computer, the next person who logs in takes them over.
- The PDF export needs a stored character, so guests have none.
