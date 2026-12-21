# D&D 5e Character Sheet

A web app for creating and maintaining Dungeons & Dragons 5e characters (2014 rules, including multiclassing). It will calculate all derived values, explain how each one came about, and export the result as a filled-in character sheet PDF.

**Status:** the rules engine (M1), SRD content from Open5e (M2), the character sheet (M3), the PDF export (M4), optional Wikidot content (M5), and the login with deployment (M6) are done. Characters are created step by step (race, class, abilities, background, equipment), then edited on the sheet with a search over the SRD content, and deleted in the browser. A finished character can be downloaded as a filled PDF character sheet. Players log in with Discord; guests keep their characters in the browser.

| Milestone | Content                                     | Done |
| --------- | ------------------------------------------- | ---- |
| M0        | Project scaffold                            | ✔    |
| M1        | Rules engine                                | ✔    |
| M2        | Open5e content provider with database cache | ✔    |
| M3        | Character API and frontend                  | ✔    |
| M4        | PDF export                                  | ✔    |
| M5        | Optional Wikidot content provider           | ✔    |
| M6        | Login and deployment                        | ✔    |
| M7        | Polish, offline mode                        |      |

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

   The first start copies the SRD 5.1 (about 600 entries) from Open5e into the database, which takes a few seconds and needs internet access once. Later starts use the copy. Set `CONTENT_OPEN5E_MIRROR_ON_STARTUP=false` to skip this.

4. Start the frontend on <http://localhost:5173>:

   ```sh
   npm --prefix frontend ci
   npm --prefix frontend run dev
   ```

   In development the frontend passes `/api` and the login paths on to the backend on port 8081.

5. Optional, for the login with Discord: create an application in the [Discord Developer Portal](https://discord.com/developers/applications), add the redirect `http://localhost:5173/login/oauth2/code/discord` under OAuth2, and set `DISCORD_CLIENT_ID` and `DISCORD_CLIENT_SECRET` in `.env`. Without them there is no login, and every character belongs to one local player. With them, visitors who do not log in are guests: their characters stay in the browser and move into their account when they log in (see [ADR 16](docs/adr/0016-login-with-discord-and-guests.md)).

6. Optional, for the PDF export: put your copy of the blank character sheet (see [Data sources and licences](#data-sources-and-licences)) somewhere outside the repository or into the ignored folder `local/`, and set `PDF_TEMPLATE` in `.env` to its path. Without it the sheet shows no PDF button.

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

A modular monolith with ports and adapters. The target structure:

```mermaid
flowchart LR
  web[frontend<br/>SvelteKit SPA] -->|REST| character
  subgraph app [backend/app, Spring Boot]
    character --> content
    export --> character
    content --> open5e[Open5e adapter]
    content --> wikidot[Wikidot adapter<br/>off by default]
  end
  app --> rules[backend/rules<br/>pure Java]
  app --> db[(PostgreSQL)]
```

`backend/rules` is a separate Maven module without Spring on its classpath, so the compiler guarantees that the rules engine stays independent of framework, database and network.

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
