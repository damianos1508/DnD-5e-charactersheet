-- Only what the player entered, as one JSON document. Derived values are never stored (ADR 9).
create table player_character (
    id         uuid        primary key,
    name       text        not null,
    data       jsonb       not null,
    updated_at timestamptz not null
);
