# D&D 5e Character Sheet

A web app for creating and maintaining Dungeons & Dragons 5e characters (2014 rules, including multiclassing). It calculates all derived values, explains how each one came about, and exports the result as a filled-in character sheet PDF.

Characters are created step by step (race, class, abilities, background, equipment), then edited on the sheet with a search over the SRD content. Players log in with Discord; guests keep their characters in the browser. The app can be installed, and without a connection it still shows the player's characters, read only.

The sheet of a level 3 hill dwarf cleric, made of SRD content only:

![The character sheet of Brunna Stonehearth, a level 3 hill dwarf cleric: hit points, armor class, the six abilities, armor, attacks, spellcasting and background, all calculated](docs/screenshots/sheet.png)

A click on a value explains how it came about:

![The explanation of her hit point maximum at the bottom of the sheet: 27 = Cleric 18 + Constitution 6 + Dwarven Toughness 3](docs/screenshots/derivation.png)

New characters are created step by step, with the SRD content to choose from and to read:

![The first step of a new character: Hill Dwarf chosen as race, with its speed, ability increases and traits, and the trait Dwarven Toughness opened](docs/screenshots/creation.png)

**Status:** all milestones are done.

| Milestone | Content                                     | Done |
| --------- | ------------------------------------------- | ---- |
| M0        | Project scaffold                            | ✔    |
| M1        | Rules engine                                | ✔    |
| M2        | Open5e content provider with database cache | ✔    |
| M3        | Character API and frontend                  | ✔    |
| M4        | PDF export                                  | ✔    |
| M5        | Optional Wikidot content provider           | ✔    |
| M6        | Login and deployment                        | ✔    |
| M7        | Polish, offline mode                        | ✔    |

## Getting started

Requirements: JDK 21 or newer, Maven 3.9, Node.js 24, Docker.

Run all commands from the repository root.

1. Copy `.env.example` to `.env` and set a password.
2. Start PostgreSQL:

   ```sh
   docker compose up -d
   ```

3. Build and start the backend on <http://localhost:8081>:

   ```sh
   mvn -f backend package -DskipTests
   java -jar backend/app/target/charsheet-app-0.1.0-SNAPSHOT.jar
   ```

   The first start copies the SRD 5.1 (about 600 entries) from Open5e into the database, which takes a few seconds and needs internet access once. Later starts use the copy. Set `CONTENT_OPEN5E_MIRROR_ON_STARTUP=false` in `.env` to skip this.

4. Start the frontend on <http://localhost:5173>:

   ```sh
   npm --prefix frontend ci
   npm --prefix frontend run dev
   ```

   In development the frontend passes `/api` and the login paths on to the backend on port 8081.

5. Optional, for the login with Discord: create an application in the [Discord Developer Portal](https://discord.com/developers/applications), add the redirect `http://localhost:5173/login/oauth2/code/discord` under OAuth2, and set `DISCORD_CLIENT_ID` and `DISCORD_CLIENT_SECRET` in `.env`. Without them there is no login, and every character belongs to one local player. With them, visitors who do not log in are guests: their characters stay in the browser and move into their account when they log in (see [ADR 16](docs/adr/0016-login-with-discord-and-guests.md)).

6. Optional, for the PDF export: put your copy of the blank character sheet (see [Data sources and licences](#data-sources-and-licences)) somewhere outside the repository or into the ignored folder `local/`, and set `PDF_TEMPLATE` in `.env` to its path. Without it the sheet shows no PDF button.

7. Optional, for content beyond the SRD: set `CONTENT_WIKIDOT_ENABLED=true` in `.env` and restart the backend. The search then also offers races, subclasses, backgrounds and spells from dnd5e.wikidot.com, such as the changeling or the Hexblade. Pages are fetched when first needed and kept in the database. A character that uses such content shows "Unknown … from wikidot" while the switch is off, and calculates again once it is on. Keep it off on a public instance (see [Data sources and licences](#data-sources-and-licences)).

### Configuration

All settings live in `.env`, which `.env.example` lists with placeholders. The backend reads the file when started from the repository root, and Docker Compose passes it on.

| Setting | Default | Effect |
| --- | --- | --- |
| `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD` | none | The database, for Compose and the backend. |
| `POSTGRES_PORT` | `5432` | Port of the development database on your machine. |
| `DISCORD_CLIENT_ID`, `DISCORD_CLIENT_SECRET` | empty | Login with Discord. Empty means no login and one local player, never on a public server. |
| `PDF_TEMPLATE` | empty | Path to your copy of the blank sheet. Empty turns the PDF export off. |
| `CONTENT_WIKIDOT_ENABLED` | `false` | Also look up content on dnd5e.wikidot.com. |
| `CONTENT_OPEN5E_MIRROR_ON_STARTUP` | `true` | Copy the SRD from Open5e on a start with an empty cache. |
| `SITE_ADDRESS` | required in `compose.prod.yaml` | The domain Caddy serves, or `http://localhost`, see [Deployment](#deployment). |
| `CHARSHEET_IMAGE` | `charsheet:local` | The image `compose.prod.yaml` runs. |

### Checks

These are the same checks the CI runs. The backend tests start their own PostgreSQL in Docker.

```sh
mvn -f backend verify
npm --prefix frontend run lint
npm --prefix frontend run check
npm --prefix frontend test
npm --prefix frontend run build
```

## Deployment

One image holds the whole app: Spring Boot serves the API and the built frontend. On a server, [Caddy](https://caddyserver.com) in front of it gets the HTTPS certificate, and PostgreSQL keeps the data. When the checks pass on `main`, the CI publishes the image to GitHub Container Registry as `ghcr.io/<owner>/<repository in lower case>:latest` (see [ADR 17](docs/adr/0017-one-image-behind-caddy.md)).

### On a server

Requirements: a server with Docker, a domain whose DNS points to it, and the ports 80 and 443 open.

1. In the Discord Developer Portal, add the redirect `https://<your domain>/login/oauth2/code/discord` to your application.
2. Clone the repository on the server, copy `.env.example` to `.env`, and set a strong `POSTGRES_PASSWORD`, `DISCORD_CLIENT_ID`, `DISCORD_CLIENT_SECRET`, `SITE_ADDRESS` (your domain, such as `charsheet.example.org`) and `CHARSHEET_IMAGE` (the image from the CI). Then make it readable for you only with `chmod 600 .env`, since it holds the Discord secret and the database password.
3. Start it:

   ```sh
   docker compose -f compose.prod.yaml up -d
   ```

   Caddy fetches the certificate with the first request. Compose refuses to start without the Discord settings, because without a login every visitor would share one player's characters.

A new package on GitHub Container Registry is private. Either make it public in its settings on GitHub, or log the server in once with `docker login ghcr.io` and a token with the scope `read:packages`.

To update, pull the newest image and restart. The app is offline for a few seconds, and players log in again:

```sh
git pull
docker compose -f compose.prod.yaml pull
docker compose -f compose.prod.yaml up -d
```

To back up the characters, with the user and database name from `.env`:

```sh
docker compose -f compose.prod.yaml exec postgres pg_dump -U charsheet charsheet > backup.sql
```

### On your own machine

The same setup runs locally over plain HTTP, without a server:

1. Add the redirect `http://localhost/login/oauth2/code/discord` to your Discord application.
2. In `.env`, keep `SITE_ADDRESS=http://localhost` and `CHARSHEET_IMAGE=charsheet:local`, and set the Discord settings.
3. Build and start it, then open <http://localhost>:

   ```sh
   docker compose -f compose.prod.yaml up -d --build
   ```

It runs as its own Compose project, `charsheet-prod`, with a database apart from the one for development. Stop it with `docker compose -f compose.prod.yaml down`.

The Wikidot adapter and the PDF export stay off unless `.env` turns them on. For the PDF export, put the template into `local/` and set `PDF_TEMPLATE=local/<file name>`; the folder is mounted read-only. On a public instance, keep both off (see [Data sources and licences](#data-sources-and-licences)).

## Architecture

A modular monolith with ports and adapters, shipped as one image behind Caddy:

```mermaid
flowchart LR
  subgraph browser [Browser]
    spa[SvelteKit SPA]
    worker[Service worker] -.->|keeps the app| spa
    spa --> kept[(Offline copies,<br/>guest characters)]
  end
  spa -->|REST over HTTPS| caddy[Caddy]
  subgraph image [One Docker image]
    subgraph app [backend/app, Spring Boot]
      login
      character
      pdf[pdf export]
      content
    end
    rules[backend/rules<br/>pure Java]
  end
  caddy --> app
  login -->|OAuth2| discord([Discord])
  pdf --> character
  character --> rules
  character --> content
  content -->|SRD 5.1| open5e([Open5e API])
  content -.->|off by default| wikidot([dnd5e.wikidot.com])
  app --> db[(PostgreSQL)]
```

`backend/rules` is a separate Maven module without Spring on its classpath, so the compiler guarantees that the rules engine stays independent of framework, database and network. `backend/app` holds the login, the characters with the calculation of the sheet, the PDF export, and the content with its providers and cache; it also serves the built frontend.

In the browser, a service worker keeps the app itself, and copies of the player's characters with their values let the sheet be read without a connection ([ADR 18](docs/adr/0018-read-the-sheet-offline.md)). The page runs only scripts and styles of its own, under a content security policy ([ADR 19](docs/adr/0019-content-security-policy-and-caching.md)). Armor and weapon proficiencies, languages and tools follow the paper sheet ([ADR 20](docs/adr/0020-proficiencies-and-languages-like-the-paper-sheet.md)).

Decisions and their reasons are recorded in [docs/adr](docs/adr).

## Data sources and licences

Game content comes from content providers and is cached in PostgreSQL with its source, fetch date and licence note, so the app keeps working when a source is down.

| Source                                         | Use                          | Licence             |
| ---------------------------------------------- | ---------------------------- | ------------------- |
| [Open5e API](https://open5e.com), SRD 5.1      | Default, always active       | CC-BY-4.0           |
| [dnd5e.wikidot.com](https://dnd5e.wikidot.com) | Optional, **off by default** | Not openly licensed |

This work includes material taken from the System Reference Document 5.1 ("SRD 5.1") by Wizards of the Coast LLC and available at <https://dnd.wizards.com/resources/systems-reference-document>. The SRD 5.1 is licensed under the Creative Commons Attribution 4.0 International License available at <https://creativecommons.org/licenses/by/4.0/legalcode>. The app fetches it through the [Open5e API](https://open5e.com). The test data in `backend/app/src/test/resources/open5e` holds short excerpts under the same licence.

The Wikidot adapter is off by default because that site contains material beyond the openly licensed SRD. It is meant for private instances only; the public demo runs without it, and content fetched from there is never committed to this repository. To use it on your own instance, set `CONTENT_WIKIDOT_ENABLED=true` in `.env`. The app then fetches a page only when a name is missing from the SRD, at most one per second, and keeps it in the database (see ADR 15).

The PDF export fills the German character sheet by André Taendler (v2.8.2, © 2022). The sheet is copyrighted and not part of this repository, so you need your own copy; `backend/app/src/main/resources/pdf/taendler-2.8.2.yml` only says which of its fields shows which value.

## Licence

The code of this project is licensed under the [MIT License](LICENSE), and so are the D20 logo and the app icons, which were drawn for it. The licence does not cover:

- the SRD 5.1 content, in the app, in the test data and in the screenshots: CC-BY-4.0, see above;
- the font [Cinzel](https://github.com/NDISCOVER/Cinzel), © 2020 The Cinzel Project Authors, licensed under the [SIL Open Font License 1.1](https://openfontlicense.org) and bundled through [Fontsource](https://fontsource.org);
- the character sheet by André Taendler and content from Wikidot, which are not part of this repository.

The libraries the app is built with keep their own licences, mostly Apache 2.0 and MIT.
