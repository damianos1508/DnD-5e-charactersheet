# D&D 5e Character Sheet

A web app to create and keep Dungeons & Dragons 5e characters (2014 rules, multiclassing included). It calculates every derived value, shows how each one came about, and can fill in your copy of a character sheet PDF.

![The character sheet of Brunna Stonehearth, a level 3 hill dwarf cleric: the six abilities and skills on the left, attacks and armor in the middle, and tabs for features, spells, gear and character on the right, with her spells open](docs/screenshots/sheet.png)

- **Create step by step:** race, class, abilities, background and equipment, with the rules text next to each choice.
- **See where a number comes from:** a click on a value explains it, such as 27 hit points = Cleric 18 + Constitution 6 + Dwarven Toughness 3.
- **Search the rules content:** races, classes, subclasses, spells and items of the SRD 5.1, the part of the official rules that is free to use. It is smaller than the books, with one subclass per class for example.
- **Look up your spells:** sorted from cantrips to 9th level; a tap opens casting time, range, duration and the effect.
- **Tick off your spell slots:** one tap for each slot you use, and one for a short or long rest.
- **Look up your features:** what class, subclass, race and background give you up to your level; a tap opens the text.
- **Get told what does not add up:** armor without proficiency, a missing subrace, more hit points than the maximum.
- **Take it to the table:** made for the phone first, installable, and readable without a connection.
- **Keep a copy:** save all your characters to a file and load them again, also in another browser or account.
- **Alone or with others:** without a login on your own computer, or on a server, where players log in with Discord and can use their phones.

| The explanation of a value | The first step of a new character |
| --- | --- |
| ![The explanation of her hit point maximum at the bottom of the sheet: 27 = Cleric 18 + Constitution 6 + Dwarven Toughness 3](docs/screenshots/derivation.png) | ![The first step of a new character: Hill Dwarf chosen as race, with its speed, ability increases and traits, and the trait Dwarven Toughness opened](docs/screenshots/creation.png) |

**Contents:** [Use it on your own computer](#use-it-on-your-own-computer) · [Development](#development) · [Deployment](#deployment) · [Configuration](#configuration) · [Architecture](#architecture) · [How it was built](#how-it-was-built) · [Data sources and licences](#data-sources-and-licences) · [Licence](#licence)

## Use it on your own computer

You only need Docker. There is no account and no login, and your characters stay in a database on your computer.

1. Install [Docker Desktop](https://www.docker.com/products/docker-desktop/) and start it. On Linux, Docker with the Compose plugin is enough.
2. Download this repository: **Code → Download ZIP** on GitHub, then unpack it. Or use `git clone`.
3. Open a terminal (on Windows: PowerShell) in the folder that contains `compose.yaml` and run:

   ```sh
   cp .env.example .env
   docker compose --profile app up -d --build
   ```

   The first time, Docker downloads and builds everything, which takes a while and needs internet access.
   If Docker says that port 5432 is already in use, another PostgreSQL runs on your computer: set `POSTGRES_PORT=5433` in `.env` and run the second line again.

4. Open <http://localhost:8081> and create a character.

From then on the app starts together with Docker Desktop. Only this computer can open it, not your phone, because without a login everyone who reaches it could change your characters. For your phone or your group, see [Deployment](#deployment).

| To | Run in the folder |
| --- | --- |
| stop it | `docker compose --profile app stop` |
| start it again, or apply a change in `.env` | `docker compose --profile app up -d` |
| update it | get the new version, keep your `.env` and the folder `local/`, then `docker compose --profile app up -d --build` |
| remove it, **with all characters** | `docker compose --profile app down -v` |

Updating, stopping, or moving the folder keeps the characters. To be safe, use **Save to a file** below the list of characters from time to time. **Load from a file** adds the characters of such a file to the list.

To back up the whole database instead, with the user and database name from `.env`:

```sh
docker compose exec postgres pg_dump -U charsheet --clean --if-exists -f /tmp/backup.sql charsheet
docker compose cp postgres:/tmp/backup.sql backup.sql
```

To restore that file, which replaces all current characters:

```sh
docker compose cp backup.sql postgres:/tmp/backup.sql
docker compose exec postgres psql -q -U charsheet -d charsheet -f /tmp/backup.sql
```

Two extras are off. To turn one on, change `.env` and run `docker compose --profile app up -d` again:

- **PDF export.** It fills the German sheet by André Taendler, version 2.8.2, which you need to have yourself (see [Data sources and licences](#data-sources-and-licences)). Put the blank PDF into the folder `local/` next to `compose.yaml`, create the folder if it is missing, and set `PDF_TEMPLATE=local/<file name>`. Every character then has a PDF button.
- **More content than the SRD,** such as the changeling or the Hexblade. Set `CONTENT_WIKIDOT_ENABLED=true`, and the search also offers races, classes, subclasses, backgrounds and spells from dnd5e.wikidot.com. While it is off, a character with such content shows "Unknown … from wikidot". For private use only.

## Development

Requirements: JDK 21 or newer, Maven 3.9, Node.js 24, Docker. Run all commands from the repository root.

1. Copy `.env.example` to `.env`, and start the database alone:

   ```sh
   docker compose up -d
   ```

   It is the same database as above, so your characters are there too. If the app from above is running, stop it first with `docker compose stop app`, because both use port 8081.

2. Build and start the backend on <http://localhost:8081>:

   ```sh
   mvn -f backend package -DskipTests
   java -jar backend/app/target/charsheet-app-0.1.0-SNAPSHOT.jar
   ```

   The first start copies the SRD 5.1, about 600 entries, from Open5e into the database.

3. Start the frontend in a second terminal, and open <http://localhost:5173>. It passes the API and the login on to the backend:

   ```sh
   npm --prefix frontend ci
   npm --prefix frontend run dev
   ```

4. Only to work on the login: create an application in the [Discord Developer Portal](https://discord.com/developers/applications), add the redirect `http://localhost:5173/login/oauth2/code/discord` under OAuth2, and set `DISCORD_CLIENT_ID` and `DISCORD_CLIENT_SECRET` in `.env`. Visitors who do not log in are then guests: their characters stay in the browser and move into their account with the login ([ADR 16](docs/adr/0016-login-with-discord-and-guests.md)).

These are the checks the CI runs. The backend tests start their own PostgreSQL in Docker.

```sh
mvn -f backend verify
npm --prefix frontend run lint
npm --prefix frontend run check
npm --prefix frontend test
npm --prefix frontend run build
```

## Deployment

For a group, the app runs on a server behind [Caddy](https://caddyserver.com), which gets the HTTPS certificate, and players log in with Discord. When the checks pass on `main`, the CI publishes the image as `ghcr.io/<owner>/<repository in lower case>:latest` ([ADR 17](docs/adr/0017-one-image-behind-caddy.md)).

Requirements: a server with Docker, a domain whose DNS points to it, and the ports 80 and 443 open.

1. Create an application in the [Discord Developer Portal](https://discord.com/developers/applications) and add the redirect `https://<your domain>/login/oauth2/code/discord` under OAuth2.
2. Clone the repository on the server and copy `.env.example` to `.env`. Set a strong `POSTGRES_PASSWORD`, `DISCORD_CLIENT_ID`, `DISCORD_CLIENT_SECRET`, `SITE_ADDRESS` (your domain, such as `charsheet.example.org`) and `CHARSHEET_IMAGE` (the image from the CI). Then run `chmod 600 .env`, since it holds secrets.
3. Start it. Compose refuses without the Discord settings, because without a login all visitors would share one player's characters.

   ```sh
   docker compose -f compose.prod.yaml up -d
   ```

A new package on GitHub Container Registry is private. Either make it public in its settings on GitHub, or log the server in once with `docker login ghcr.io` and a token with the scope `read:packages`.

To update, which takes the app offline for a few seconds and logs the players out:

```sh
git pull
docker compose -f compose.prod.yaml pull
docker compose -f compose.prod.yaml up -d
```

Players can save their own characters to a file in the app. To back up those of everyone, with the user and database name from `.env`:

```sh
docker compose -f compose.prod.yaml exec -T postgres pg_dump -U charsheet --clean --if-exists charsheet > backup.sql
```

To restore them, which replaces all current characters:

```sh
docker compose -f compose.prod.yaml exec -T postgres psql -q -U charsheet -d charsheet < backup.sql
```

To try this setup on your own computer first, add the redirect `http://localhost/login/oauth2/code/discord` to the Discord application, keep `SITE_ADDRESS=http://localhost` and `CHARSHEET_IMAGE=charsheet:local`, start it with `docker compose -f compose.prod.yaml up -d --build`, and open <http://localhost>. It has a database of its own.

Keep the PDF export and Wikidot off on a public instance (see [Data sources and licences](#data-sources-and-licences)).

An account holds up to 100 characters. Neither the app nor Caddy limits how many requests a visitor sends, so a flood of them can slow the server down or stop it. If you open the app to strangers, turn on the protection your hosting provider offers against this, or put a service with such a limit in front.

## Configuration

All settings are in `.env`. `.env.example` explains them, and its values work on your own computer as they are.

| Setting | Default | Effect |
| --- | --- | --- |
| `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD` | required | The database. It keeps the values of its first start, so choose them before that. |
| `POSTGRES_PORT` | `5432` | Port of the database on your computer. |
| `PDF_TEMPLATE` | empty | Path to your copy of the blank sheet, in Docker below `local/`. Empty means no PDF export. |
| `CONTENT_WIKIDOT_ENABLED` | `false` | Also look up content on dnd5e.wikidot.com. |
| `CONTENT_OPEN5E_MIRROR_ON_STARTUP` | `true` | Copy the SRD from Open5e when the app starts without a copy. |
| `DISCORD_CLIENT_ID`, `DISCORD_CLIENT_SECRET` | empty | Login with Discord, required on a server. The app on your own computer ignores them. |
| `SITE_ADDRESS` | required on a server | The domain Caddy serves. |
| `CHARSHEET_IMAGE` | `charsheet:local` | The image the server runs. |

## Architecture

A modular monolith with ports and adapters, shipped as one image:

```mermaid
flowchart LR
  subgraph browser [Browser]
    spa[SvelteKit SPA]
    worker[Service worker] -.->|keeps the app| spa
    spa --> kept[(Offline copies,<br/>guest characters)]
  end
  spa -->|REST, on a server<br/>through Caddy| app
  subgraph image [One Docker image]
    subgraph app [backend/app, Spring Boot]
      login
      character
      pdf[pdf export]
      content
    end
    rules[backend/rules<br/>pure Java]
  end
  login -->|OAuth2, optional| discord([Discord])
  pdf --> character
  character --> rules
  character --> content
  content -->|SRD 5.1| open5e([Open5e API])
  content -.->|off by default| wikidot([dnd5e.wikidot.com])
  app --> db[(PostgreSQL)]
```

- **`backend/rules`** calculates. It is a Maven module of its own without Spring on its classpath, so the compiler keeps it free of framework, database and network. The build fails unless its tests cover every line and branch.
- **`backend/app`** holds the login, the characters, the PDF export and the content providers with their cache, and serves the built frontend. Derived values are never stored, only calculated.
- **`frontend`** is a static SvelteKit app. A service worker and copies of the player's characters let the sheet be read offline ([ADR 18](docs/adr/0018-read-the-sheet-offline.md)). The page runs only scripts and styles of its own ([ADR 19](docs/adr/0019-content-security-policy-and-caching.md)).

The decisions and their reasons are recorded in [docs/adr](docs/adr). M0 to M7 in there are the milestones in which the project was built.

## How it was built

I built this project with an AI assistant. I set the scope and the rules, chose between the options recorded in [docs/adr](docs/adr), and accepted each milestone before the next one began.

I worked on the code of all three parts myself, so that I know my way around each of them: passive perception, multiclass spell slots and the total load in the rules engine, deleting characters in the backend, and the death saves in the frontend, as well as the coverage check in the build. The assistant wrote the rest.

## Data sources and licences

Game content comes from content providers and is kept in PostgreSQL with its source, fetch date and licence note, so the app works on when a source is down.

| Source                                         | Use                          | Licence             |
| ---------------------------------------------- | ---------------------------- | ------------------- |
| [Open5e API](https://open5e.com), SRD 5.1      | Default, always active       | CC-BY-4.0           |
| [dnd5e.wikidot.com](https://dnd5e.wikidot.com) | Optional, **off by default** | Not openly licensed |

This work includes material taken from the System Reference Document 5.1 ("SRD 5.1") by Wizards of the Coast LLC and available at <https://dnd.wizards.com/resources/systems-reference-document>. The SRD 5.1 is licensed under the Creative Commons Attribution 4.0 International License available at <https://creativecommons.org/licenses/by/4.0/legalcode>. The app fetches it through the [Open5e API](https://open5e.com). The test data in `backend/app/src/test/resources/open5e` holds short excerpts under the same licence.

**Why Wikidot is off by default:** the site contains material beyond the openly licensed SRD. The adapter is meant for private instances only, and content fetched from there is never committed to this repository. It fetches each list of names once, and a page only when a name is missing from the SRD. It sends at most one request per second and keeps the answers in the database ([ADR 15](docs/adr/0015-wikidot-pages-on-demand.md)).

**The PDF export** fills the German character sheet by André Taendler (v2.8.2, © 2022). The sheet is copyrighted and not part of this repository, so you need your own copy; `backend/app/src/main/resources/pdf/taendler-2.8.2.yml` only says which of its fields shows which value.

## Licence

The code of this project is licensed under the [MIT License](LICENSE): you may use, change and share it, as long as the copyright notice stays with it. The same goes for the D20 logo and the app icons, which were drawn for this project. The licence does not cover:

- the SRD 5.1 content, in the app, in the test data and in the screenshots: CC-BY-4.0, see above;
- the font [Cinzel](https://github.com/NDISCOVER/Cinzel), © 2020 The Cinzel Project Authors, licensed under the [SIL Open Font License 1.1](https://openfontlicense.org) and bundled through [Fontsource](https://fontsource.org);
- the character sheet by André Taendler and content from Wikidot, which are not part of this repository.

The libraries the app is built with keep their own licences, mostly Apache 2.0 and MIT.
