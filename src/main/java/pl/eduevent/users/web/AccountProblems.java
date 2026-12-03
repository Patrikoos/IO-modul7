package pl.eduevent.users.web;

import tools.jackson.databind.json.JsonMapper;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import pl.eduevent.users.api.AccessDeniedException;
import pl.eduevent.users.api.AccountConflictException;
import pl.eduevent.users.api.AccountInUseException;
import pl.eduevent.users.api.InvalidCredentialsException;
import pl.eduevent.users.api.InvalidInputException;
import pl.eduevent.users.api.InvalidSessionException;
import pl.eduevent.users.api.UserNotFoundException;

@RestControllerAdvice(basePackageClasses = AuthController.class)
class AccountProblems {
    private static final String UNAUTHORIZED = "Wymagane są prawidłowe dane uwierzytelniające.";
    private static final String FORBIDDEN = "Brak uprawnień do operacji.";
    private final JsonMapper json;

    AccountProblems(JsonMapper json) {
        this.json = json;
    }

    @ExceptionHandler(InvalidInputException.class)
    ProblemDetail invalid(InvalidInputException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    ProblemDetail malformed() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Niepoprawna treść żądania.");
    }

    @ExceptionHandler({InvalidSessionException.class, InvalidCredentialsException.class})
    ResponseEntity<ProblemDetail> unauthorized() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
                .body(ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, UNAUTHORIZED));
    }

    @ExceptionHandler(AccessDeniedException.class)
    ProblemDetail forbidden() {
        return ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN, FORBIDDEN);
    }

    @ExceptionHandler(UserNotFoundException.class)
    ProblemDetail missing(UserNotFoundException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
    }

    @ExceptionHandler({AccountConflictException.class, AccountInUseException.class})
    ProblemDetail conflict(RuntimeException ex) {
        return ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
    }

    void writeUnauthorized(HttpServletResponse response) throws IOException {
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        write(response, ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, UNAUTHORIZED));
    }

    void writeForbidden(HttpServletResponse response) throws IOException {
        write(response, forbidden());
    }

    private void write(HttpServletResponse response, ProblemDetail problem) throws IOException {
        response.setStatus(problem.getStatus());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        json.writeValue(response.getOutputStream(), problem);
    }
}
