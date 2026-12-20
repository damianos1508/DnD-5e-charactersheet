# 3. Maven, with compiler warnings and Checkstyle as lint

Date: 2026-12-20. Status: accepted

## Context

The backend needs a build tool for two modules, and the CI must reject code that fails linting.

## Options

Build tool:

1. **Maven**: declarative and widely known, but verbose, and custom build steps are awkward.
2. **Gradle**: shorter files, faster incremental builds and more flexible, but the build is itself code to understand and maintain.

Lint, in addition to `javac -Xlint:all -Werror`:

1. **Nothing more**: no extra dependency, but no style checks.
2. **Spotless**: formats code automatically.
3. **Checkstyle**: reports style violations against a rule file, but does not fix them.

## Decision

Maven, because this build needs nothing beyond standard plugins. Compiler warnings count as errors, and Checkstyle runs in the `validate` phase with a short rule file of our own (`backend/checkstyle.xml`).

## Consequences

- `mvn verify` runs the same checks locally and in the CI.
- The rule file only contains rules we can justify, instead of the several dozen in the Sun or Google presets. It has to be extended by hand when needed.
- Checkstyle's version is pinned separately, because the Maven plugin's default version cannot parse Java 21 syntax.
