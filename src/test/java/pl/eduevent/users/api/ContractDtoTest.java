package pl.eduevent.users.api;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ContractDtoTest {
    private final ObjectMapper json = new ObjectMapper();
    private final UUID userId = UUID.randomUUID();

    @Test
    void registrationAcceptsPasswordWithoutSerializingOrPrintingIt() throws Exception {
        RegisterRequest request = json.readValue("""
                {"login":"alicja","password":"sekret tylko na wejściu","firstName":"Alicja",
                 "lastName":"Nowak","email":"a@example.edu"}
                """, RegisterRequest.class);

        assertThat(request.password()).isEqualTo("sekret tylko na wejściu");
        assertThat(request.toString()).doesNotContain(request.password());
        assertFields(request, "login", "firstName", "lastName", "email");
    }

    @Test
    void onlyLoginResponseCarriesSessionCredentialAndDiagnosticTextHidesIt() {
        UUID sessionId = UUID.randomUUID();
        SessionDto session = new SessionDto(sessionId, Instant.parse("2026-01-01T00:00:00Z"));

        assertFields(session, "sessionId", "expiresAt");
        assertThat(json.valueToTree(session).get("sessionId").asText()).isEqualTo(sessionId.toString());
        assertThat(session.toString()).doesNotContain(sessionId.toString());
    }

    @Test
    void directoryViewsContainOnlyDataNeededByTheirConsumers() {
        assertFields(new AuthenticatedUserDto(userId, Role.ORGANIZER), "id", "role");
        assertFields(new UserNameDto(userId, "Alicja", "Nowak"), "id", "firstName", "lastName");
        assertFields(new UserContactDto(userId, "a@example.edu"), "id", "email");
    }

    @Test
    void accountViewsContainOnlyDocumentedFields() {
        assertFields(new UserProfileDto(userId, "alicja", "Alicja", "Nowak", "a@example.edu", Role.ADMIN),
                "id", "login", "firstName", "lastName", "email", "role");
        assertFields(new AdminUserDto(userId, "alicja", "Alicja", "Nowak", "a@example.edu", Role.ADMIN),
                "id", "login", "firstName", "lastName", "email", "role");
        assertFields(new UpdateProfileRequest("Alicja", "Nowak", "a@example.edu"),
                "firstName", "lastName", "email");
    }

    private void assertFields(Object dto, String... expected) {
        JsonNode node = json.valueToTree(dto);
        List<String> names = new ArrayList<>();
        names.addAll(node.propertyNames());
        assertThat(names).containsExactlyInAnyOrder(expected);
    }
}
