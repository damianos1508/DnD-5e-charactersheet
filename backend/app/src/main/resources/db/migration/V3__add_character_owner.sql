-- Whose character it is: "discord:" and the Discord user ID, or "local" on an instance without login (ADR 16).
-- Characters stored before the login belong to the local player.
alter table player_character add column owner text not null default 'local';
alter table player_character alter column owner drop default;
create index player_character_owner on player_character (owner, updated_at desc);
