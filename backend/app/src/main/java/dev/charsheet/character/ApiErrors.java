package dev.charsheet.character;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Answers that are the same for every endpoint that calculates a character. */
@RestControllerAdvice
class ApiErrors {

    @ExceptionHandler
    ProblemDetail incomplete(IncompleteCharacterException e) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.UNPROCESSABLE_CONTENT,
                "The character cannot be calculated yet.");
        problem.setProperty("problems", e.problems());
        return problem;
    }

    /** PostgreSQL takes every text except one with a NUL character, so sending the same again does not help. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ProblemDetail unstorable() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST,
                "A text contains a character that cannot be stored.");
    }
}
