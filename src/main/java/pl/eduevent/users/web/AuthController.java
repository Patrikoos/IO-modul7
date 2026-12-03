package pl.eduevent.users.web;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import pl.eduevent.users.api.IAuth;
import pl.eduevent.users.api.RegisterRequest;
import pl.eduevent.users.api.SessionDto;
import pl.eduevent.users.api.UserProfileDto;
import org.springframework.security.core.annotation.AuthenticationPrincipal;

import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;

@RestController
@RequestMapping("/api/v1/auth")
class AuthController {
    private final IAuth auth;

    AuthController(IAuth auth) {
        this.auth = auth;
    }

    @PostMapping(value = "/register", consumes = APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    UserProfileDto register(@RequestBody RegisterRequest request) {
        return auth.register(request);
    }

    @PostMapping(value = "/login", consumes = APPLICATION_JSON_VALUE)
    SessionDto login(@RequestBody LoginRequest request) {
        return auth.login(request.login(), request.password());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void logout(@AuthenticationPrincipal SessionPrincipal caller) {
        auth.logout(caller.sessionId());
    }

    record LoginRequest(String login, @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String password) {
        @Override
        public String toString() {
            return "LoginRequest[redacted]";
        }
    }
}
