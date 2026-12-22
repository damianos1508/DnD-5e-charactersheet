# 26. Characters as a file

Date: 2026-12-22. Status: accepted

## Context

The only backup was a dump of the database, made with two commands in a terminal. Players on a server cannot do that at all, and guests have their characters in the browser only.

## Decisions

**Two buttons under the list of characters.** One saves all characters of the player to a JSON file, the other reads such a file. A daily backup by a container of its own was rejected for now: it would protect the whole server without anyone thinking of it, but not help a single player. For a server the dump stays the way to go.

**The browser does the work.** It already can list, read and create characters, for guests, for players with an account and without a login. So the file needs nothing new on the server.

**Reading a file only adds.** Its characters become new ones, and those already there stay as they are. Replacing characters could destroy newer changes. The server checks every entry before the first is stored, and if storing fails on the way, those already added are taken back.

## Consequences

- A file only helps if someone saved it. Nothing reminds the player.
- Reading the same file twice brings every character twice.
- Content is stored by name (ADR 9), so on another instance a character shows what that instance knows.
