package pl.eduevent.users.web;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import pl.eduevent.users.api.AdminUserDto;
import pl.eduevent.users.api.InvalidInputException;
import pl.eduevent.users.api.IUserProfile;
import pl.eduevent.users.api.Role;
import pl.eduevent.users.api.RegisterRequest;
import pl.eduevent.users.api.UserProfileDto;

import static org.springframework.http.MediaType.APPLICATION_JSON_VALUE;

@RestController
@RequestMapping("/api/v1/admin/users")
class AdminController {
    private final IUserProfile profiles;

    AdminController(IUserProfile profiles) {
        this.profiles = profiles;
    }

    @GetMapping
    List<AdminUserDto> list(@AuthenticationPrincipal SessionPrincipal caller) {
        return profiles.getAllUsers(caller.sessionId());
    }

    @PatchMapping(value = "/{userId}/role", consumes = APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changeRole(@AuthenticationPrincipal SessionPrincipal caller, @PathVariable String userId,
                    @RequestBody ChangeRoleRequest request) {
        profiles.changeUserRole(caller.sessionId(), parseId(userId), request.role());
    }

    @PostMapping(consumes = APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    UserProfileDto create(@AuthenticationPrincipal SessionPrincipal caller, @RequestBody RegisterRequest request) {
        return profiles.createUser(caller.sessionId(), request);
    }

    @DeleteMapping("/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal SessionPrincipal caller, @PathVariable String userId) {
        profiles.deleteUser(caller.sessionId(), parseId(userId));
    }

    @PatchMapping(value = "/{userId}/login", consumes = APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changeLogin(@AuthenticationPrincipal SessionPrincipal caller, @PathVariable String userId,
                     @RequestBody ChangeLoginRequest request) {
        profiles.changeUserLogin(caller.sessionId(), parseId(userId), request.newLogin());
    }

    @PatchMapping(value = "/{userId}/password", consumes = APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void resetPassword(@AuthenticationPrincipal SessionPrincipal caller, @PathVariable String userId,
                       @RequestBody ResetPasswordRequest request) {
        profiles.resetUserPassword(caller.sessionId(), parseId(userId), request.newPassword());
    }

    private static UUID parseId(String userId) {
        return HttpUuid.parse(userId).orElseThrow(() -> new InvalidInputException("Niepoprawny identyfikator konta."));
    }

    record ChangeLoginRequest(String newLogin) {}

    record ResetPasswordRequest(@JsonProperty(access = JsonProperty.Access.WRITE_ONLY) String newPassword) {
        @Override
        public String toString() {
            return "ResetPasswordRequest[redacted]";
        }
    }

    record ChangeRoleRequest(Role role) {}
}
