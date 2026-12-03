package pl.eduevent.users.web;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.Enumeration;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;
import pl.eduevent.users.api.AuthenticatedUserDto;
import pl.eduevent.users.api.IAuth;
import pl.eduevent.users.api.InvalidSessionException;

final class BearerSessionFilter extends OncePerRequestFilter {
    private static final String SCHEME = "Bearer ";
    private final IAuth auth;
    private final RequestMatcher publicEndpoints;
    private final RequestMatcher optionalBearerEndpoints;
    private final AccountProblems errors;

    BearerSessionFilter(IAuth auth, RequestMatcher publicEndpoints, RequestMatcher optionalBearerEndpoints,
                        AccountProblems errors) {
        this.auth = auth;
        this.publicEndpoints = publicEndpoints;
        this.optionalBearerEndpoints = optionalBearerEndpoints;
        this.errors = errors;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return publicEndpoints.matches(request)
                || (optionalBearerEndpoints.matches(request) && request.getHeader(HttpHeaders.AUTHORIZATION) == null);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Optional<UUID> session = parse(request.getHeaders(HttpHeaders.AUTHORIZATION));
        if (session.isEmpty()) {
            errors.writeUnauthorized(response);
            return;
        }

        AuthenticatedUserDto user;
        try {
            user = auth.validateSession(session.get());
        } catch (InvalidSessionException ex) {
            errors.writeUnauthorized(response);
            return;
        }

        SessionPrincipal principal = new SessionPrincipal(user.id(), session.get());
        var authority = new SimpleGrantedAuthority("ROLE_" + user.role().name());
        SecurityContext context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(principal, null, List.of(authority)));
        SecurityContextHolder.setContext(context);
        chain.doFilter(request, response);
    }

    static Optional<UUID> parse(Enumeration<String> headers) {
        if (!headers.hasMoreElements()) {
            return Optional.empty();
        }
        String header = headers.nextElement();
        if (headers.hasMoreElements() || !header.regionMatches(true, 0, SCHEME, 0, SCHEME.length())) {
            return Optional.empty();
        }
        return HttpUuid.parse(header.substring(SCHEME.length()));
    }
}
