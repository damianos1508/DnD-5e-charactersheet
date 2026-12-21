package dev.charsheet.character;

import java.time.Clock;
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

    /** Most recently changed first. */
    public List<CharacterSummary> findAll() {
        return jdbc.sql("select id, name, updated_at from player_character order by updated_at desc")
                .query((row, rowNumber) -> new CharacterSummary(row.getObject("id", UUID.class),
                        row.getString("name"), row.getObject("updated_at", OffsetDateTime.class).toInstant()))
                .list();
    }

    public Optional<CharacterDocument> findById(UUID id) {
        return jdbc.sql("select data from player_character where id = ?")
                .param(id)
                .query(String.class)
                .optional()
                .map(data -> json.readValue(data, CharacterDocument.class));
    }

    public CharacterSummary create(CharacterDocument document) {
        var summary = new CharacterSummary(UUID.randomUUID(), document.name(), clock.instant());
        jdbc.sql("""
                insert into player_character (id, name, data, updated_at)
                values (:id, :name, cast(:data as jsonb), :updatedAt)
                """)
                .param("id", summary.id())
                .param("name", document.name())
                .param("data", json.writeValueAsString(document))
                .param("updatedAt", OffsetDateTime.ofInstant(summary.updatedAt(), ZoneOffset.UTC))
                .update();
        return summary;
    }

    /** False if there is no such character. */
    public boolean update(UUID id, CharacterDocument document) {
        return jdbc.sql("""
                update player_character set name = :name, data = cast(:data as jsonb), updated_at = :updatedAt
                where id = :id
                """)
                .param("id", id)
                .param("name", document.name())
                .param("data", json.writeValueAsString(document))
                .param("updatedAt", now())
                .update() == 1;
    }

    /** False if there is no such character. */
    public boolean delete(UUID id) {
        return jdbc.sql("delete from player_character where id = ?")
                .param(id)
                .update() == 1;
    }

    private OffsetDateTime now() {
        return OffsetDateTime.ofInstant(clock.instant(), ZoneOffset.UTC);
    }
}
