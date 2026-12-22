package dev.charsheet.character;

import dev.charsheet.login.CurrentPlayer;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/**
 * Stores what the player entered, each player's characters apart (ADR 16), and calculates a sheet from it without
 * storing anything (ADR 9).
 */
@RestController
class CharacterController {

    /** Of one account, so that nobody can fill the disk of a server (ADR 16). */
    static final int MAX_CHARACTERS = 100;

    /** When the character was last changed. Not an ETag, as proxies rewrite those when they compress (ADR 27). */
    private static final String VERSION = "Character-Version";

    private final CharacterRepository characters;
    private final SheetCalculator calculator;
    private final CurrentPlayer player;

    CharacterController(CharacterRepository characters, SheetCalculator calculator, CurrentPlayer player) {
        this.characters = characters;
        this.calculator = calculator;
        this.player = player;
    }

    @GetMapping("/api/characters")
    List<CharacterSummary> list() {
        return characters.findAll(player.owner());
    }

    // synchronized, so that requests at the same time cannot all count before the first of them is stored.
    @PostMapping("/api/characters")
    synchronized ResponseEntity<CharacterSummary> create(@RequestBody CharacterDocument document) {
        if (player.loginEnabled() && characters.findAll(player.owner()).size() >= MAX_CHARACTERS) {
            throw new ResponseStatusException(HttpStatus.CONFLICT);
        }
        CharacterSummary created = characters.create(player.owner(), document);
        return ResponseEntity.created(URI.create("/api/characters/" + created.id())).body(created);
    }

    @GetMapping("/api/characters/{id}")
    ResponseEntity<CharacterDocument> get(@PathVariable UUID id) {
        return characters.findById(player.owner(), id)
                .map(stored -> ResponseEntity.ok()
                        .header(VERSION, stored.updatedAt().toString())
                        .body(stored.document()))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    /** Refuses with 412 what is based on an older version than the stored one (ADR 27). */
    @PutMapping("/api/characters/{id}")
    ResponseEntity<Void> update(@PathVariable UUID id, @RequestHeader(VERSION) Instant version,
            @RequestHeader("Character-Tab") String tab, @RequestBody CharacterDocument document) {
        Optional<Instant> saved = characters.update(player.owner(), id, document, version, tab);
        if (saved.isEmpty()) {
            boolean exists = characters.findById(player.owner(), id).isPresent();
            throw new ResponseStatusException(exists ? HttpStatus.PRECONDITION_FAILED : HttpStatus.NOT_FOUND);
        }
        return ResponseEntity.noContent().header(VERSION, saved.get().toString()).build();
    }

    @DeleteMapping("/api/characters/{id}")
    ResponseEntity<Void> delete(@PathVariable UUID id) {
        if (!characters.delete(player.owner(), id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return ResponseEntity.noContent().build();
    }

    /** Calculates without storing, so the frontend can show values while the player edits; also for guests. */
    @PostMapping("/api/sheet")
    Sheet sheet(@RequestBody CharacterDocument document) {
        return calculator.calculate(document);
    }
}
