package pl.eduevent.users.web;

import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import pl.eduevent.users.api.IUserProfile;
import pl.eduevent.users.api.UpdateProfileRequest;
import pl.eduevent.users.api.UserProfileDto;

import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;

@RestController
@RequestMapping("/api/v1/users/me")
class ProfileController {
    private final IUserProfile profiles;

    ProfileController(IUserProfile profiles) {
        this.profiles = profiles;
    }

    @GetMapping
    UserProfileDto get(@AuthenticationPrincipal SessionPrincipal caller) {
        return profiles.getOwnProfile(caller.sessionId());
    }

    @PatchMapping(consumes = APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void update(@AuthenticationPrincipal SessionPrincipal caller, @RequestBody UpdateProfileRequest request) {
        profiles.updateProfile(caller.sessionId(), request);
    }

    @PatchMapping(value = "/login", consumes = APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changeLogin(@AuthenticationPrincipal SessionPrincipal caller, @RequestBody ChangeLoginRequest request) {
        profiles.changeLogin(caller.sessionId(), request.newLogin());
    }

    @PatchMapping(value = "/password", consumes = APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changePassword(@AuthenticationPrincipal SessionPrincipal caller, @RequestBody ChangePasswordRequest request) {
        profiles.changePassword(caller.sessionId(), request.oldPassword(), request.newPassword());
    }

    record ChangeLoginRequest(String newLogin) {}

    record ChangePasswordRequest(
            @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String oldPassword,
            @JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String newPassword) {
        @Override
        public String toString() {
            return "ChangePasswordRequest[redacted]";
        }
    }
}
