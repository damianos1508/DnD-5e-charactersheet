# 17. One image behind Caddy

Date: 2026-12-21. Status: accepted

## Context

M6 brings the public demo. The app should run on one small server, and its owner should update it by hand. There is no server yet, so the same setup must also run on one machine.

## Decisions

**One image for the whole app.** The Dockerfile builds the frontend, puts it into the static resources of the backend, and builds the jar. Spring Boot then serves the API and the frontend from one origin, so the session cookie, `SameSite` and the CSRF token need no cross-origin setup. Its pages exist only in the browser, so `/characters/**` gets `index.html`. A separate web server for the frontend was rejected: one more container, and two origins. The image build skips the tests, which need Docker; the CI runs them before. The app runs as an unprivileged user.

**Caddy in front for HTTPS.** Caddy gets and renews the certificate from Let's Encrypt for the domain in `SITE_ADDRESS`, with no further configuration. It passes on the address the browser used, and the app reads it (`server.request.header.forwarded.strategy: web-server`), so the redirect to Discord points to the public address and cookies get the `Secure` flag. Rejected: nginx with certbot (more moving parts), TLS in Spring Boot itself (certificate renewal by hand).

**`compose.prod.yaml` next to the development `compose.yaml`.** It runs as its own project, `charsheet-prod`, so a local test never touches the development database. PostgreSQL has no published port. Compose refuses to start without the Discord settings (ADR 16).

**A private instance is the profile `app` in `compose.yaml`** (added 2026-12-22). `docker compose --profile app up -d --build` runs the same image without Caddy and without a login, published on `127.0.0.1` only. It shares the database with development, so characters are the same in both, and the project has a fixed name, so they do not depend on the name of the folder. Rejected: a third Compose file, with longer commands and a database of its own; and making the Discord settings optional in `compose.prod.yaml`, where forgetting them would open a server to everyone.

**The CI publishes, the owner updates.** After the backend and frontend checks pass on `main`, a CI job builds the image and pushes it to GitHub Container Registry, tagged `latest` and with the commit. On the server, `docker compose pull` and `up -d` update by hand. Rejected: automatic updates on the server (an untested moment of downtime nobody watches), images only for version tags (one more step for every update of a demo).

**The local test runs over plain HTTP.** On `http://localhost` Caddy leaves out HTTPS, so the browser shows no certificate warning. The `Secure` flag of cookies and the HTTPS redirect are therefore only exercised on the server.

**PDF template and Wikidot stay off.** Both are not openly licensed. `local/` is mounted read-only into the container, so `PDF_TEMPLATE=local/<file>` in `.env` works in development and in the image alike; the README asks to leave both off on public instances.

## Consequences

- An update restarts the app: it is offline for a few seconds, and players log in again.
- Writing requests must state their length, or the app answers 411 (ADR 16). Browsers do for the bodies this frontend sends, and Caddy passes the length on, checked over HTTP/1.1 and HTTP/2.
- Backups are by hand, with `pg_dump` as the README shows. Docker keeps at most 30 MB of logs per service, and a failed login leaves a warning with Discord's reason in the app's log.
- A new package on GitHub Container Registry is private: the server logs in, or the owner makes it public.
- Static files are served without long cache headers (until ADR 19).
