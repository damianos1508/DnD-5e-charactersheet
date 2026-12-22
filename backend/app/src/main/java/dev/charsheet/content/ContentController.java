package dev.charsheet.content;

import java.util.List;
import java.util.Optional;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Search and details for the guided creation and the autocomplete, from all switched-on providers. */
@RestController
@RequestMapping("/api/content")
class ContentController {

    private final ContentProvider content;

    ContentController(ContentProvider content) {
        this.content = content;
    }

    /**
     * Names containing the query, those starting with it first. An empty query lists the first entries. For
     * subclasses, {@code forClass} keeps only those of that class.
     */
    @GetMapping("/search")
    List<SearchHit> search(@RequestParam(defaultValue = "") String query, @RequestParam ContentType type,
            @RequestParam(defaultValue = "") String forClass) {
        return type == ContentType.SUBCLASS && !forClass.isBlank()
                ? content.searchSubclasses(query.strip(), forClass.strip())
                : content.search(query.strip(), type);
    }

    @GetMapping("/races/{name}")
    Race race(@PathVariable String name) {
        return found(content.findRace(name));
    }

    @GetMapping("/classes/{name}")
    ClassDetails characterClass(@PathVariable String name) {
        return found(content.findClass(name));
    }

    @GetMapping("/backgrounds/{name}")
    Background background(@PathVariable String name) {
        return found(content.findBackground(name));
    }

    @GetMapping("/items/{name}")
    Item item(@PathVariable String name) {
        return found(content.findItem(name));
    }

    private static <T> T found(Optional<T> entry) {
        return entry.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }
}
