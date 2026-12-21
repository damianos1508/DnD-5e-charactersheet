package dev.charsheet.character;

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
}
