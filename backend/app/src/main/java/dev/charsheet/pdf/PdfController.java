package dev.charsheet.pdf;

import dev.charsheet.character.CharacterDocument;
import dev.charsheet.character.CharacterRepository;
import dev.charsheet.character.SheetCalculator;
import dev.charsheet.character.StoredCharacter;
import dev.charsheet.content.ContentProvider;
import dev.charsheet.login.CurrentPlayer;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Downloads a character as a filled PDF character sheet (ADR 14). */
@RestController
class PdfController {

    private final CharacterRepository characters;
    private final SheetCalculator calculator;
    private final ContentProvider content;
    private final PdfExporter exporter;
    private final CurrentPlayer player;

    PdfController(CharacterRepository characters, SheetCalculator calculator, ContentProvider content,
            PdfExporter exporter, CurrentPlayer player) {
        this.characters = characters;
        this.calculator = calculator;
        this.content = content;
        this.exporter = exporter;
        this.player = player;
    }

    /** Whether a template is configured; without one the frontend leaves out the export. */
    @GetMapping("/api/pdf")
    Map<String, Boolean> status() {
        return Map.of("available", exporter.available());
    }

    @GetMapping("/api/characters/{id}/pdf")
    ResponseEntity<byte[]> export(@PathVariable UUID id) throws IOException {
        if (!exporter.available()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "The PDF export is not set up, see PDF_TEMPLATE");
        }
        CharacterDocument document = characters.findById(player.owner(), id)
                .map(StoredCharacter::document)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        byte[] pdf = exporter.export(PdfValues.of(document, calculator.calculate(document), content));
        String name = document.name() == null || document.name().isBlank() ? "character" : document.name().strip();
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.attachment()
                        .filename(name + ".pdf", StandardCharsets.UTF_8).build().toString())
                .body(pdf);
    }
}
