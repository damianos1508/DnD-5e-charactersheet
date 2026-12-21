package dev.charsheet.content.wikidot;

import java.io.Serial;

/** Wikidot could not be reached or sent a page the parsers do not understand. */
class WikidotException extends RuntimeException {

    @Serial
    private static final long serialVersionUID = 1L;

    WikidotException(String message) {
        super(message);
    }

    WikidotException(String message, Throwable cause) {
        super(message, cause);
    }
}
