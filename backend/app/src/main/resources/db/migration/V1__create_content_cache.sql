-- Game content from external providers, stored as the provider returned it (ADR 8).
-- A few hundred rows per provider, so no index beyond the primary key.
create table content_cache (
    source       text        not null,
    type         text        not null,
    key          text        not null,
    name         text        not null,
    payload      jsonb       not null,
    license_note text        not null,
    fetched_at   timestamptz not null,
    primary key (source, type, key)
);
