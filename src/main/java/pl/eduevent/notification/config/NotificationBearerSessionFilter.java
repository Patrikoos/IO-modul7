package pl.eduevent.notification.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import pl.eduevent.notification.exception.ApiErrorResponse;
import pl.eduevent.users.api.AuthenticatedUserDto;
import pl.eduevent.users.api.IAuth;
import pl.eduevent.users.api.InvalidSessionException;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.Enumeration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

final class NotificationBearerSessionFilter extends OncePerRequestFilter {
    private static final String SCHEME = "Bearer ";
    private static final String UNAUTHORIZED_MESSAGE = "Wymagane są prawidłowe dane uwierzytelniające.";

    private final IAuth auth;
    private final JsonMapper jsonMapper;

    NotificationBearerSessionFilter(IAuth auth, JsonMapper jsonMapper) {
        this.auth = auth;
        this.jsonMapper = jsonMapper;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Optional<UUID> sessionId = parseBearerUuid(request.getHeaders(HttpHeaders.AUTHORIZATION));
        if (sessionId.isEmpty()) {
            writeUnauthorized(request, response);
            return;
        }

        AuthenticatedUserDto user;
        try {
            user = auth.validateSession(sessionId.get());
        } catch (InvalidSessionException ex) {
            writeUnauthorized(request, response);
            return;
        }

        var authority = new SimpleGrantedAuthority("ROLE_" + user.role().name());
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(user.id().toString(), null, List.of(authority))
        );
        SecurityContextHolder.setContext(context);
        chain.doFilter(request, response);
    }

    static Optional<UUID> parseBearerUuid(Enumeration<String> headers) {
        if (!headers.hasMoreElements()) {
            return Optional.empty();
        }
        String header = headers.nextElement();
        if (headers.hasMoreElements() || !header.regionMatches(true, 0, SCHEME, 0, SCHEME.length())) {
            return Optional.empty();
        }
        String token = header.substring(SCHEME.length());
        if (token.length() != 36) {
            return Optional.empty();
        }
        try {
            UUID id = UUID.fromString(token);
            return id.toString().equalsIgnoreCase(token) ? Optional.of(id) : Optional.empty();
        } catch (IllegalArgumentException ex) {
            return Optional.empty();
        }
    }

    private void writeUnauthorized(HttpServletRequest request, HttpServletResponse response) throws IOException {
        response.setStatus(HttpStatus.UNAUTHORIZED.value());
        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        ApiErrorResponse body = ApiErrorResponse.of(
                HttpStatus.UNAUTHORIZED.value(),
                HttpStatus.UNAUTHORIZED.getReasonPhrase(),
                UNAUTHORIZED_MESSAGE,
                request.getRequestURI()
        );
        jsonMapper.writeValue(response.getOutputStream(), body);
    }
}
