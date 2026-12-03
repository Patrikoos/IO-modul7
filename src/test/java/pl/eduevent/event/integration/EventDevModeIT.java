package pl.eduevent.event.integration;

import static org.springframework.http.HttpHeaders.AUTHORIZATION;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import pl.eduevent.users.PostgresIntegrationTest;

@SpringBootTest(properties = "eduevent.dev.stub-auth=true")
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class EventDevModeIT extends PostgresIntegrationTest {
    @Autowired private MockMvc http;

    @Test
    void explicitDemoAllowsAnonymousEventManagementOnlyWithoutBearer() throws Exception {
        http.perform(get("/api/events/my")).andExpect(status().isOk());
        http.perform(get("/api/events/my").header(AUTHORIZATION, "Bearer invalid"))
                .andExpect(status().isUnauthorized());
        http.perform(get("/api/v1/users/me")).andExpect(status().isUnauthorized());
    }
}
