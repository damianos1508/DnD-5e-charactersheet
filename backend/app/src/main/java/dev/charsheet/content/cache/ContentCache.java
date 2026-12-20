package dev.charsheet.content.cache;

import dev.charsheet.content.ContentType;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Content of all providers in PostgreSQL. Lookups by name ignore case. */
@Repository
public class ContentCache {

    private final JdbcClient jdbc;

    public ContentCache(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    /** Inserts the entries or replaces those with the same source, type and key. */
    @Transactional
    public void saveAll(List<CachedEntry> entries) {
        for (CachedEntry entry : entries) {
            jdbc.sql("""
                    insert into content_cache (source, type, key, name, payload, license_note, fetched_at)
                    values (:source, :type, :key, :name, cast(:payload as jsonb), :licenseNote, :fetchedAt)
                    on conflict (source, type, key) do update set name = excluded.name, payload = excluded.payload,
                        license_note = excluded.license_note, fetched_at = excluded.fetched_at
                    """)
                    .param("source", entry.source())
                    .param("type", entry.type().name())
                    .param("key", entry.key())
                    .param("name", entry.name())
                    .param("payload", entry.payload())
                    .param("licenseNote", entry.licenseNote())
                    .param("fetchedAt", OffsetDateTime.ofInstant(entry.fetchedAt(), ZoneOffset.UTC))
                    .update();
        }
    }

    public int count(String source, ContentType type) {
        return jdbc.sql("select count(*) from content_cache where source = ? and type = ?")
                .params(source, type.name())
                .query(Integer.class)
                .single();
    }

    public Optional<CachedEntry> find(String source, ContentType type, String name) {
        return jdbc.sql("""
                select * from content_cache where source = ? and type = ? and lower(name) = lower(?)
                order by key limit 1
                """)
                .params(source, type.name(), name)
                .query(ContentCache::entry)
                .optional();
    }

    public Optional<CachedEntry> findByKey(String source, ContentType type, String key) {
        return jdbc.sql("select * from content_cache where source = ? and type = ? and key = ?")
                .params(source, type.name(), key)
                .query(ContentCache::entry)
                .optional();
    }

    /** Names containing the query, those starting with it first. */
    public List<CachedEntry> search(String source, ContentType type, String query, int limit) {
        String literal = query.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
        return jdbc.sql("""
                select * from content_cache
                where source = :source and type = :type and name ilike '%' || :query || '%'
                order by name not ilike :query || '%', name
                limit :limit
                """)
                .param("source", source)
                .param("type", type.name())
                .param("query", literal)
                .param("limit", limit)
                .query(ContentCache::entry)
                .list();
    }

    private static CachedEntry entry(ResultSet row, int rowNumber) throws SQLException {
        return new CachedEntry(row.getString("source"), ContentType.valueOf(row.getString("type")),
                row.getString("key"), row.getString("name"), row.getString("payload"),
                row.getString("license_note"), row.getObject("fetched_at", OffsetDateTime.class).toInstant());
    }
}
