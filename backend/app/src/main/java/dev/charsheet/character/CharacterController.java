package dev.charsheet.character;

import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Stores what the player entered, and calculates a sheet from it without storing anything (ADR 9). */
// shortcut: no login and no limit on document size, add both in M6 before the public demo.
@RestController
class CharacterController {

    private final CharacterRepository characters;
    private final SheetCalculator calculator;

    CharacterController(CharacterRepository characters, SheetCalculator calculator) {
        this.characters = characters;
        this.calculator = calculator;
    }

    @GetMapping("/api/characters")
    List<CharacterSummary> list() {
        return characters.findAll();
    }

    @PostMapping("/api/characters")
    ResponseEntity<CharacterSummary> create(@RequestBody CharacterDocument document) {
        CharacterSummary created = characters.create(document);
        return ResponseEntity.created(URI.create("/api/characters/" + created.id())).body(created);
    }

    @GetMapping("/api/characters/{id}")
    CharacterDocument get(@PathVariable UUID id) {
        return characters.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    @PutMapping("/api/characters/{id}")
    ResponseEntity<Void> update(@PathVariable UUID id, @RequestBody CharacterDocument document) {
        if (!characters.update(id, document)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/api/characters/{id}")
    ResponseEntity<Void> delete(@PathVariable UUID id) {
        if (!characters.delete(id)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return ResponseEntity.noContent().build();
    }

    /** Calculates without storing, so the frontend can show values while the player edits. */
    @PostMapping("/api/sheet")
    Sheet sheet(@RequestBody CharacterDocument document) {
        return calculator.calculate(document);
    }

    @ExceptionHandler
    ProblemDetail incomplete(IncompleteCharacterException e) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT,
                "The character cannot be calculated yet.");
        problem.setProperty("problems", e.problems());
        return problem;
    }
}
