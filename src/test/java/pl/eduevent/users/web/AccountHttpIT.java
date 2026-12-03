package pl.eduevent.users.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import jakarta.servlet.http.Cookie;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.MockMvcPrint;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import pl.eduevent.users.PostgresIntegrationTest;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "server.address=127.0.0.1")
@AutoConfigureMockMvc(print = MockMvcPrint.NONE)
class AccountHttpIT extends PostgresIntegrationTest {
    private static final String REGISTER = "/api/v1/auth/register";
    private static final String LOGIN = "/api/v1/auth/login";
    private static final String LOGOUT = "/api/v1/auth/logout";
    private static final String ME = "/api/v1/users/me";
    private static final String ADMIN_USERS = "/api/v1/admin/users";
    private static final String ROLE = ADMIN_USERS + "/{id}/role";
    private static final String PASSWORD = "Hasło konta testowego";
    private static final String NEW_PASSWORD = "Zmienione hasło testowe";

    @Autowired private MockMvc http;
    @Autowired private ObjectMapper json;
    @Autowired private JdbcTemplate sql;
    @LocalServerPort private int port;

    @BeforeEach
    void clearIsolatedDatabase() {
        sql.execute("truncate table user_sessions, users cascade");
    }

    @Test
    void embeddedServerPublishesOpenApiAndChallengesProfileRequests() throws Exception {
        URI base = URI.create("http://127.0.0.1:" + port);
        try (HttpClient client = HttpClient.newHttpClient()) {
            var specification = client.send(HttpRequest.newBuilder(base.resolve("/openapi/module-1.yaml")).build(),
                    HttpResponse.BodyHandlers.ofString());
            assertThat(specification.statusCode()).isEqualTo(200);
            assertThat(specification.body()).startsWith("openapi: 3.1.0").contains("/api/v1/auth/register:");

            var response = client.send(HttpRequest.newBuilder(base.resolve(ME)).build(),
                    HttpResponse.BodyHandlers.ofString());
            assertThat(response.statusCode()).isEqualTo(401);
            assertThat(response.headers().firstValue("WWW-Authenticate")).contains("Bearer");
            assertThat(response.headers().firstValue("Set-Cookie")).isEmpty();
            assertThat(json.readTree(response.body()).get("status").asInt()).isEqualTo(401);
        }
    }

    @Test
    void publicRegistrationCreatesOnlyParticipantAndInvalidLoginsLeaveNoSession() throws Exception {
        Map<String, Object> input = registration("anna");
        input.put("role", "ADMIN");
        send(post(REGISTER), input).andExpect(status().isBadRequest());
        input.remove("role");
        input.put("id", UUID.randomUUID().toString());
        send(post(REGISTER), input).andExpect(status().isBadRequest());
        input.remove("id");
        input.put("email", "błędny adres");
        send(post(REGISTER), input).andExpect(status().isBadRequest());
        http.perform(post(REGISTER).contentType(APPLICATION_JSON).content("{")).andExpect(status().isBadRequest());
        assertThat(count("select count(*) from users")).isZero();

        JsonNode profile = register("anna");
        assertFields(profile, "id", "login", "firstName", "lastName", "email", "role");
        assertThat(profile.path("role").asText()).isEqualTo("PARTICIPANT");
        send(post(REGISTER), registration("anna")).andExpect(status().isConflict());
        input = registration("maria");
        input.put("email", " ANNA@EXAMPLE.PL ");
        send(post(REGISTER), input).andExpect(status().isConflict());
        assertThat(count("select count(*) from users")).isOne();

        JsonNode unknownLogin = read(login("maria", PASSWORD).andExpect(status().isUnauthorized()));
        JsonNode wrongPassword = read(login("anna", NEW_PASSWORD).andExpect(status().isUnauthorized()));
        assertThat(unknownLogin.path("detail")).isEqualTo(wrongPassword.path("detail"));
        assertThat(wrongPassword.toString()).doesNotContain(NEW_PASSWORD);
        assertThat(count("select count(*) from user_sessions")).isZero();
    }

    @Test
    void editsAreScopedToSessionOwnerAndLogoutRevokesPresentedToken() throws Exception {
        String ownerId = register("anna").get("id").asText();
        String otherId = register("maria").get("id").asText();
        String owner = bearer("anna");
        String other = bearer("maria");
        http.perform(get(ME).header(AUTHORIZATION, owner))
                .andExpect(status().isOk()).andExpect(jsonPath("$.id").value(ownerId));
        http.perform(get("/api/v1/users/{id}", otherId).header(AUTHORIZATION, owner))
                .andExpect(status().isNotFound());
        http.perform(get("/api/v1/users/{id}/contact", otherId).header(AUTHORIZATION, owner))
                .andExpect(status().isNotFound());

        Map<String, Object> edit = new HashMap<>(Map.of("firstName", "Łucja", "lastName", "Żuk", "email", "L@UW.PL"));
        edit.put("userId", otherId);
        send(patch(ME).header(AUTHORIZATION, owner), edit).andExpect(status().isBadRequest());
        edit.remove("userId");
        edit.put("email", "maria@example.pl");
        send(patch(ME).header(AUTHORIZATION, owner), edit).andExpect(status().isConflict());
        edit.put("email", " L@UW.PL ");
        send(patch(ME).header(AUTHORIZATION, owner), edit).andExpect(status().isNoContent());
        send(patch(ME + "/login").header(AUTHORIZATION, owner), Map.of("newLogin", "maria"))
                .andExpect(status().isConflict());
        send(patch(ME + "/login").header(AUTHORIZATION, owner), Map.of("newLogin", " LUCJA "))
                .andExpect(status().isNoContent());
        http.perform(get(ME).header(AUTHORIZATION, owner)).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(ownerId)).andExpect(jsonPath("$.login").value("lucja"))
                .andExpect(jsonPath("$.email").value("l@uw.pl")).andExpect(jsonPath("$.firstName").value("Łucja"));
        login("anna", PASSWORD).andExpect(status().isUnauthorized());
        login("lucja", PASSWORD).andExpect(status().isOk());

        http.perform(post(LOGOUT).header(AUTHORIZATION, owner)).andExpect(status().isNoContent());
        http.perform(get(ME).header(AUTHORIZATION, owner)).andExpect(status().isUnauthorized());
        http.perform(get(ME).header(AUTHORIZATION, other)).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(otherId)).andExpect(jsonPath("$.email").value("maria@example.pl"));
    }

    @Test
    void passwordRotationChecksOldPasswordAndRevokesEveryOwnerSession() throws Exception {
        register("anna");
        String first = bearer("anna");
        String second = bearer("anna");
        Map<String, String> wrong = Map.of("oldPassword", "inne hasło", "newPassword", NEW_PASSWORD);
        JsonNode problem = read(send(patch(ME + "/password").header(AUTHORIZATION, first), wrong)
                .andExpect(status().isUnauthorized()));
        assertThat(problem.toString()).doesNotContain(wrong.get("oldPassword"), NEW_PASSWORD, first.substring(7));
        send(patch(ME + "/password").header(AUTHORIZATION, first), Map.of("oldPassword", PASSWORD, "newPassword", "x"))
                .andExpect(status().isBadRequest());
        http.perform(get(ME).header(AUTHORIZATION, second)).andExpect(status().isOk());

        send(patch(ME + "/password").header(AUTHORIZATION, first), Map.of("oldPassword", PASSWORD, "newPassword", NEW_PASSWORD))
                .andExpect(status().isNoContent());
        http.perform(get(ME).header(AUTHORIZATION, first)).andExpect(status().isUnauthorized());
        http.perform(get(ME).header(AUTHORIZATION, second)).andExpect(status().isUnauthorized());
        login("anna", PASSWORD).andExpect(status().isUnauthorized());
        login("anna", NEW_PASSWORD).andExpect(status().isOk());
    }

    @Test
    void adminManagesAccountAndRevokesSessionsOnPasswordResetAndDeletion() throws Exception {
        UUID operator = UUID.fromString(register("operator").get("id").asText());
        register("anna");
        sql.update("update users set role = 'ADMIN' where id = ?", operator);
        String admin = bearer("operator");
        String participant = bearer("anna");
        http.perform(post(ADMIN_USERS)).andExpect(status().isUnauthorized());
        send(post(ADMIN_USERS).header(AUTHORIZATION, participant), registration("maria"))
                .andExpect(status().isForbidden());

        JsonNode account = read(send(post(ADMIN_USERS).header(AUTHORIZATION, admin), registration("maria"))
                .andExpect(status().isCreated()));
        assertFields(account, "id", "login", "firstName", "lastName", "email", "role");
        assertThat(account.get("role").asText()).isEqualTo("PARTICIPANT");
        String path = ADMIN_USERS + "/" + account.get("id").asText();
        send(post(ADMIN_USERS).header(AUTHORIZATION, admin), registration("maria"))
                .andExpect(status().isConflict());
        send(patch(path + "/login").header(AUTHORIZATION, participant), Map.of("newLogin", "maria2"))
                .andExpect(status().isForbidden());
        send(patch(path + "/password").header(AUTHORIZATION, participant), Map.of("newPassword", NEW_PASSWORD))
                .andExpect(status().isForbidden());
        http.perform(delete(path).header(AUTHORIZATION, participant)).andExpect(status().isForbidden());
        send(patch(path + "/login").header(AUTHORIZATION, admin), Map.of("newLogin", "anna"))
                .andExpect(status().isConflict());
        send(patch(path + "/login").header(AUTHORIZATION, admin), Map.of("newLogin", " MARIA2 "))
                .andExpect(status().isNoContent());
        login("maria", PASSWORD).andExpect(status().isUnauthorized());
        String firstSession = bearer("maria2");
        String secondSession = bearer("maria2");

        send(patch(path + "/password").header(AUTHORIZATION, admin), Map.of("newPassword", "x"))
                .andExpect(status().isBadRequest());
        http.perform(get(ME).header(AUTHORIZATION, firstSession)).andExpect(status().isOk());
        send(patch(path + "/password").header(AUTHORIZATION, admin), Map.of("newPassword", NEW_PASSWORD))
                .andExpect(status().isNoContent());
        for (String revoked : List.of(firstSession, secondSession)) {
            http.perform(get(ME).header(AUTHORIZATION, revoked)).andExpect(status().isUnauthorized());
        }
        login("maria2", PASSWORD).andExpect(status().isUnauthorized());
        String newSession = "Bearer " + read(login("maria2", NEW_PASSWORD).andExpect(status().isOk()))
                .get("sessionId").asText();
        http.perform(delete(path).header(AUTHORIZATION, admin)).andExpect(status().isNoContent());
        http.perform(get(ME).header(AUTHORIZATION, newSession)).andExpect(status().isUnauthorized());
        login("maria2", NEW_PASSWORD).andExpect(status().isUnauthorized());
        http.perform(delete(path).header(AUTHORIZATION, admin)).andExpect(status().isNotFound());
    }

    @Test
    void adminChangesTakeEffectOnExistingSessionsAndNumericRolesAreRejected() throws Exception {
        UUID operator = UUID.fromString(register("operator").get("id").asText());
        String member = register("anna").get("id").asText();
        sql.update("update users set role = 'ADMIN' where id = ?", operator);
        String admin = bearer("operator");
        String user = bearer("anna");
        for (String limitedRole : List.of("PARTICIPANT", "ORGANIZER")) {
            changeRole(admin, member, limitedRole).andExpect(status().isNoContent());
            http.perform(get(ME).header(AUTHORIZATION, user)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.role").value(limitedRole));
            http.perform(get(ADMIN_USERS).header(AUTHORIZATION, user)).andExpect(status().isForbidden());
            changeRole(user, UUID.randomUUID().toString(), "ADMIN").andExpect(status().isForbidden());
        }
        changeRole(admin, member, 0).andExpect(status().isBadRequest());
        changeRole(admin, member, "INVALID").andExpect(status().isBadRequest());
        changeRole(admin, "invalid-uuid", "ADMIN").andExpect(status().isBadRequest());
        changeRole(admin, UUID.randomUUID().toString(), "ADMIN").andExpect(status().isNotFound());
        changeRole(admin, member, "ADMIN").andExpect(status().isNoContent());
        JsonNode list = read(http.perform(get(ADMIN_USERS).header(AUTHORIZATION, user)).andExpect(status().isOk()));
        assertThat(list.size()).isEqualTo(2);
        for (JsonNode account : list) {
            assertFields(account, "id", "login", "firstName", "lastName", "email", "role");
        }
        changeRole(admin, member, "ORGANIZER").andExpect(status().isNoContent());
        http.perform(get(ADMIN_USERS).header(AUTHORIZATION, user)).andExpect(status().isForbidden());
    }

    @Test
    void guestsCannotUseAnyProtectedOperationAndOnlyAnActiveBearerAuthenticates() throws Exception {
        UUID id = UUID.fromString(register("anna").get("id").asText());
        for (MockHttpServletRequestBuilder request : List.of(post(LOGOUT), get(ME), patch(ME),
                patch(ME + "/login"), patch(ME + "/password"), get(ADMIN_USERS), patch(ROLE, id))) {
            http.perform(request).andExpect(status().isUnauthorized());
        }
        JsonNode session = read(login("anna", PASSWORD).andExpect(status().isOk())
                .andExpect(cookie().doesNotExist("JSESSIONID")));
        assertFields(session, "sessionId", "expiresAt");
        String token = session.get("sessionId").asText();
        String bearer = "Bearer " + token;
        http.perform(get(ME).cookie(new Cookie("JSESSIONID", token))).andExpect(status().isUnauthorized());
        http.perform(get(ME).param("sessionId", token)).andExpect(status().isUnauthorized());
        http.perform(get(ME).header(AUTHORIZATION, "Basic " + token)).andExpect(status().isUnauthorized());
        http.perform(get(ME).header(AUTHORIZATION, "Bearer 1-1-1-1-1")).andExpect(status().isUnauthorized());
        http.perform(get(ME).header(AUTHORIZATION, bearer, bearer)).andExpect(status().isUnauthorized());
        http.perform(get(ME).header(AUTHORIZATION, bearer)).andExpect(status().isOk());
        sql.update("""
                update user_sessions set created_at = now() - interval '2 hours',
                expires_at = now() - interval '1 hour' where id = ?
                """, UUID.fromString(token));
        http.perform(get(ME).header(AUTHORIZATION, bearer)).andExpect(status().isUnauthorized());
    }

    @Test
    void guestCatalogListsOnlyPublishedEventsAndCountsConfirmedSeats() throws Exception {
        UUID organizer = UUID.fromString(register("organizer").get("id").asText());
        UUID attendee = UUID.fromString(register("attendee").get("id").asText());
        sql.update("update users set role = 'ORGANIZER' where id = ?", organizer);
        UUID category = sql.queryForObject("select id from event_categories order by name limit 1", UUID.class);
        UUID published = UUID.randomUUID();
        UUID draft = UUID.randomUUID();
        UUID archived = UUID.randomUUID();
        for (var entry : Map.of(published, "PUBLISHED", draft, "DRAFT", archived, "ARCHIVED").entrySet()) {
            sql.update("""
                    insert into events (id, title, event_date, event_time, location, capacity,
                        status, organizer_id, category_id)
                    values (?, 'Catalog event', current_date + 1, '12:00', 'Hall', 1, ?, ?, ?)
                    """, entry.getKey(), entry.getValue(), organizer, category);
        }
        sql.update("insert into event_registrations (event_id, user_id, status) values (?, ?, 'CONFIRMED')",
                published, attendee);
        sql.update("insert into event_registrations (event_id, user_id, status) values (?, ?, 'WAITLIST')",
                published, organizer);
        http.perform(get("/api/events"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].event.id").value(published.toString()))
                .andExpect(jsonPath("$[0].event.availableSeats").value(0))
                .andExpect(jsonPath("$[0].event.registeredCount").value(1))
                .andExpect(jsonPath("$[0].organizerName").value("Anna Żak"));
        http.perform(get("/api/events/{id}", published)).andExpect(status().isOk());
        http.perform(get("/api/events/{id}", draft)).andExpect(status().isForbidden());
        http.perform(get("/api/events/my")).andExpect(status().isUnauthorized());
        http.perform(post("/api/events")).andExpect(status().isUnauthorized());
        http.perform(delete("/api/events/{id}", published)).andExpect(status().isUnauthorized());
    }

    @Test
    void eventsUseTheVerifiedAccountAndReactivationRequiresFreshLogin() throws Exception {
        UUID userId = UUID.fromString(register("organizer").get("id").asText());
        String oldBearer = bearer("organizer");
        String secondBearer = bearer("organizer");
        http.perform(get("/api/events/my")).andExpect(status().isUnauthorized());
        http.perform(get("/api/events/my").header(AUTHORIZATION, oldBearer)).andExpect(status().isForbidden());

        sql.update("update users set role = 'ORGANIZER' where id = ?", userId);
        UUID categoryId = sql.queryForObject("select id from event_categories order by name limit 1", UUID.class);
        ResultActions created = send(post("/api/events").header(AUTHORIZATION, oldBearer), Map.of(
                "title", "Integration workshop", "date", LocalDate.now().plusDays(7).toString(),
                "time", "12:00", "durationMinutes", 90, "location", "Main hall", "capacity", 50,
                "categoryId", categoryId, "publishImmediately", false));
        var creationResponse = created.andReturn().getResponse();
        assertThat(creationResponse.getStatus()).withFailMessage(creationResponse.getContentAsString()).isEqualTo(201);
        JsonNode event = read(created);
        assertThat(event.get("organizerId").asText()).isEqualTo(userId.toString());
        http.perform(get("/api/events/{id}", event.get("id").asText())).andExpect(status().isForbidden());

        UUID operator = UUID.fromString(register("operator").get("id").asText());
        sql.update("update users set role = 'ADMIN' where id = ?", operator);
        http.perform(delete(ADMIN_USERS + "/{id}", userId).header(AUTHORIZATION, bearer("operator")))
                .andExpect(status().isConflict());
        http.perform(get(ME).header(AUTHORIZATION, oldBearer)).andExpect(status().isOk());
        http.perform(get("/api/events/{id}", event.get("id").asText()).header(AUTHORIZATION, oldBearer))
                .andExpect(status().isOk());

        sql.update("update users set is_active = false where id = ?", userId);
        login("organizer", PASSWORD).andExpect(status().isUnauthorized());
        http.perform(get(ME).header(AUTHORIZATION, oldBearer)).andExpect(status().isUnauthorized());
        assertThat(sql.queryForObject("select count(*) from user_sessions where user_id = ? and is_active",
                Integer.class, userId)).isZero();

        sql.update("update users set is_active = true where id = ?", userId);
        for (String revoked : List.of(oldBearer, secondBearer)) {
            http.perform(get(ME).header(AUTHORIZATION, revoked)).andExpect(status().isUnauthorized());
        }
        String fresh = bearer("organizer");
        http.perform(get("/api/events/my").header(AUTHORIZATION, fresh)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(event.get("id").asText()));
    }

    private Map<String, Object> registration(String login) {
        return new HashMap<>(Map.of("login", login, "password", PASSWORD, "firstName", "Anna",
                "lastName", "Żak", "email", login + "@example.pl"));
    }

    private JsonNode register(String login) throws Exception {
        return read(send(post(REGISTER), registration(login)).andExpect(status().isCreated()));
    }

    private ResultActions login(String login, String password) throws Exception {
        return send(post(LOGIN), Map.of("login", login, "password", password));
    }

    private String bearer(String login) throws Exception {
        return "Bearer " + read(login(login, PASSWORD).andExpect(status().isOk())).get("sessionId").asText();
    }

    private ResultActions changeRole(String bearer, String id, Object role) throws Exception {
        return send(patch(ROLE, id).header(AUTHORIZATION, bearer), Map.of("role", role));
    }

    private ResultActions send(MockHttpServletRequestBuilder request, Map<String, ?> body) throws Exception {
        return http.perform(request.contentType(APPLICATION_JSON).content(json.writeValueAsBytes(body)));
    }

    private JsonNode read(ResultActions actions) throws Exception {
        return json.readTree(actions.andReturn().getResponse().getContentAsByteArray());
    }

    private int count(String query) {
        return sql.queryForObject(query, Integer.class);
    }

    private void assertFields(JsonNode node, String... expected) {
        List<String> fields = new ArrayList<>();
        fields.addAll(node.propertyNames());
        assertThat(fields).containsExactlyInAnyOrder(expected);
    }
}
