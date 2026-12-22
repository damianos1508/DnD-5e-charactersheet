-- The open sheet that saved last: it may save again without having heard back from the server (ADR 27).
alter table player_character add column saved_by text;
