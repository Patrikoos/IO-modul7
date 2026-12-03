package pl.eduevent.users.web;

import tools.jackson.databind.ObjectMapper;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class BearerSessionFilterTest {
    private static final UUID TOKEN = UUID.fromString("c529bab7-aa88-45f2-8ab3-31de11d54b18");

    @Test
    void acceptsOneCanonicalUuidAndCaseInsensitiveScheme() {
        var headers = Collections.enumeration(List.of("bEaReR " + TOKEN.toString().toUpperCase(Locale.ROOT)));
        assertThat(BearerSessionFilter.parse(headers)).contains(TOKEN);
    }

    @Test
    void requiresExactlyOneHeaderIncludingWhenDuplicatesAreIdentical() {
        String header = "Bearer " + TOKEN;
        assertThat(BearerSessionFilter.parse(Collections.emptyEnumeration())).isEmpty();
        assertThat(BearerSessionFilter.parse(Collections.enumeration(List.of(header, header)))).isEmpty();
        assertThat(BearerSessionFilter.parse(Collections.enumeration(List.of(header + ", " + header)))).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Bearer 1-2-3-4-5",
            "Bearer  c529bab7-aa88-45f2-8ab3-31de11d54b18",
            "Bearer c529bab7-aa88-45f2-8ab3-31de11d54b18 ",
            "Bearer c529bab7-aa88-45f2-8ab3-31de11d54b1z",
            "Bearer +529bab7-aa88-45f2-8ab3-31de11d54b18",
            "Basic c529bab7-aa88-45f2-8ab3-31de11d54b18",
            "c529bab7-aa88-45f2-8ab3-31de11d54b18"
    })
    void rejectsMalformedCredentials(String header) {
        assertThat(BearerSessionFilter.parse(Collections.enumeration(List.of(header)))).isEmpty();
    }

    @Test
    void principalIdentifiesTheAccountWithoutPrintingOrSerializingSessionCredentials() throws Exception {
        UUID userId = UUID.randomUUID();
        SessionPrincipal principal = new SessionPrincipal(userId, TOKEN);
        assertThat(principal.getName()).isEqualTo(userId.toString());
        assertThat(principal.toString()).doesNotContain(TOKEN.toString());
        assertThat(new ObjectMapper().writeValueAsString(principal)).doesNotContain(TOKEN.toString());
    }
}
