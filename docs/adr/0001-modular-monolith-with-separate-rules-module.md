# 1. Modular monolith with a separate rules module

Date: 2026-12-20. Status: accepted

## Context

The app has four backend concerns: rules engine, content providers, characters and PDF export. One developer works on it and it runs on one server. The rules engine holds the hardest logic and must be testable without Spring, a database or network access.

## Options

1. **One Maven module**, boundaries checked by ArchUnit tests. Simplest build, but a violation is only found when tests run.
2. **Two modules**: `rules` (pure Java) and `app` (everything else).
3. **Five modules**, one per concern plus a start module. Every boundary is enforced by the compiler, at the price of five build files and more wiring.

Microservices were ruled out: they add network failures and deployment effort without a scaling or team problem to solve.

## Decision

Option 2, with ports and adapters inside `app`: the rest of the app depends on the `ContentProvider` interface, and Open5e and Wikidot are adapters behind it.

## Consequences

- Importing Spring in `rules` does not compile. The most important boundary needs no discipline and no extra test.
- The boundaries between `content`, `character` and `export` are packages, so they rely on convention. If they erode, ArchUnit tests or a further module split are the next step.
