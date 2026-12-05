package pl.eduevent.attendance.config;

import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import pl.eduevent.users.api.AuthenticatedUserDto;
import pl.eduevent.users.api.IAuth;
import pl.eduevent.users.api.InvalidSessionException;
import pl.eduevent.users.api.Role;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AttendanceBearerSessionFilterTest {

    private static final UUID SESSION_ID = UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID USER_ID = UUID.fromString("22222222-2222-2222-2222-222222222222");

    @Mock
    private IAuth auth;

    private AttendanceBearerSessionFilter filter;

    @BeforeEach
    void setUp() {
        filter = new AttendanceBearerSessionFilter(auth, JsonMapper.builder().build());
        SecurityContextHolder.clearContext();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Poprawny nagłówek Bearer ustawia użytkownika i rolę w SecurityContextHolder")
    void validBearerToken_populatesSecurityContextAndContinuesChain() throws Exception {
        when(auth.validateSession(SESSION_ID))
                .thenReturn(new AuthenticatedUserDto(USER_ID, Role.ORGANIZER));

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/attendance/my");
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + SESSION_ID);
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        assertThat(authentication).isNotNull();
        assertThat(authentication.isAuthenticated()).isTrue();
        assertThat(authentication.getName()).isEqualTo(USER_ID.toString());
        assertThat(authentication.getAuthorities())
                .extracting("authority")
                .containsExactly("ROLE_ORGANIZER");
    }

    @Test
    @DisplayName("Brak nagłówka Authorization zwraca 401 i przerywa łańcuch filtrów")
    void missingAuthorizationHeader_returns401() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/attendance/my");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getHeader(HttpHeaders.WWW_AUTHENTICATE)).isEqualTo("Bearer");
        assertThat(response.getContentAsString()).contains("\"status\":401");
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verifyNoInteractions(auth);
        verify(chain, never()).doFilter(request, response);
    }

    @Test
    @DisplayName("Niepoprawny format UUID w Bearer zwraca 401 bez wywołania IAuth")
    void malformedBearerToken_returns401() throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/attendance/my");
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer not-a-uuid");
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getHeader(HttpHeaders.WWW_AUTHENTICATE)).isEqualTo("Bearer");
        verifyNoInteractions(auth);
        verify(chain, never()).doFilter(request, response);
    }

    @Test
    @DisplayName("Nieważna sesja w IAuth zwraca 401 i nie przekazuje żądania dalej")
    void invalidSession_returns401() throws Exception {
        when(auth.validateSession(SESSION_ID)).thenThrow(new InvalidSessionException());

        MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/attendance/my");
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + SESSION_ID);
        MockHttpServletResponse response = new MockHttpServletResponse();
        FilterChain chain = mock(FilterChain.class);

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(response.getHeader(HttpHeaders.WWW_AUTHENTICATE)).isEqualTo("Bearer");
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verify(chain, never()).doFilter(request, response);
    }
}
