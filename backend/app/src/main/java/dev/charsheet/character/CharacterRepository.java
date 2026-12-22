package dev.charsheet.character;

import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

@Repository
public class CharacterRepository {

    private final JdbcClient jdbc;
    private final JsonMapper json;
    private final Clock clock;

    public CharacterRepository(JdbcClient jdbc, JsonMapper json, Clock clock) {
        this.jdbc = jdbc;
        this.json = json;
        this.clock = clock;
    }

    /** The owner's characters, most recently changed first. */
    public List<CharacterSummary> findAll(String owner) {
        return jdbc.sql("select id, name, updated_at from player_character where owner = ? order by updated_at desc")
                .param(owner)
                .query((row, rowNumber) -> new CharacterSummary(row.getObject("id", UUID.class),
                        row.getString("name"), row.getObject("updated_at", OffsetDateTime.class).toInstant()))
                .list();
    }

    /** Empty also for a character of someone else, so others cannot tell that it exists. */
    public Optional<StoredCharacter> findById(String owner, UUID id) {
        return jdbc.sql("select data, updated_at from player_character where id = ? and owner = ?")
                .param(id)
                .param(owner)
                .query((row, rowNumber) -> new StoredCharacter(
                        json.readValue(row.getString("data"), CharacterDocument.class),
                        row.getObject("updated_at", OffsetDateTime.class).toInstant()))
                .optional();
    }

    public CharacterSummary create(String owner, CharacterDocument document) {
        var summary = new CharacterSummary(UUID.randomUUID(), document.name(), clock.instant());
        jdbc.sql("""
                insert into player_character (id, owner, name, data, updated_at)
                values (:id, :owner, :name, cast(:data as jsonb), :updatedAt)
                """)
                .param("id", summary.id())
                .param("owner", owner)
                .param("name", document.name())
                .param("data", json.writeValueAsString(document))
                .param("updatedAt", OffsetDateTime.ofInstant(summary.updatedAt(), ZoneOffset.UTC))
                .update();
        return summary;
    }

    /**
     * Stores a change made to the version of that time, and returns the time of the new one. Empty if the owner has no
     * such character, or if someone else has changed it since (ADR 27).
     */
    public Optional<Instant> update(String owner, UUID id, CharacterDocument document, Instant version, String tab) {
        return jdbc.sql("""
                update player_character
                set name = :name, data = cast(:data as jsonb), updated_at = :updatedAt, saved_by = :tab
                where id = :id and owner = :owner and (updated_at = :version or saved_by = :tab)
                returning updated_at
                """)
                .param("id", id)
                .param("owner", owner)
                .param("name", document.name())
                .param("data", json.writeValueAsString(document))
                .param("updatedAt", OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC))
                .param("version", OffsetDateTime.ofInstant(version, ZoneOffset.UTC))
                .param("tab", tab)
                .query(OffsetDateTime.class)
                .optional()
                .map(OffsetDateTime::toInstant);
    }

    /** False if the owner has no such character. */
    public boolean delete(String owner, UUID id) {
        return jdbc.sql("delete from player_character where id = ? and owner = ?")
                .param(id)
                .param(owner)
                .update() == 1;
    }
}
