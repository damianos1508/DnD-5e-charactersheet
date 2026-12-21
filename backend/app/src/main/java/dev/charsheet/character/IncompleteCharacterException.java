package dev.charsheet.character;

import java.util.List;

/** The character cannot be calculated yet. {@code problems} tell the player what to add or fix. */
public class IncompleteCharacterException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    private final transient List<String> problems;

    public IncompleteCharacterException(List<String> problems) {
        super(String.join("; ", problems));
        this.problems = List.copyOf(problems);
    }

    public List<String> problems() {
        return problems;
    }
}
