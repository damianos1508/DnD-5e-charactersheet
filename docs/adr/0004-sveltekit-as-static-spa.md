# 4. SvelteKit as a static single-page app

Date: 2026-12-20. Status: accepted

## Context

The frontend is a mobile-first, installable app with a character list, a sheet view, a guided creation flow and offline reading. All data comes from the Spring Boot API.

## Options

Framework:

1. **React**: the largest ecosystem and the most job postings, but more boilerplate.
2. **Svelte 5**: less code, a smaller bundle and direct form bindings, which suits a form-heavy sheet, but fewer ready-made components and fewer job postings.

Setup:

1. **Svelte with plain Vite**: smallest setup, but routing needs an extra package.
2. **SvelteKit with `adapter-static`**: routing included and the officially recommended path.

## Decision

Svelte 5 with SvelteKit, server-side rendering switched off (`ssr = false`), built to static files.

Svelte was chosen over React because it feels simpler to work with, and deliberately because it is not the default choice.

## Consequences

- Production needs no Node.js server, any web server can deliver the files. It must answer unknown paths with `index.html`.
- SvelteKit's server features stay unused; Spring Boot is the only backend.
- The first visit shows nothing until JavaScript has loaded. That is acceptable for a personal tool that search engines do not need to index.
- Accessible widgets such as autocomplete need a library or our own work in M3.
