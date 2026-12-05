package pl.eduevent.attendance.config;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.context.NullSecurityContextRepository;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import pl.eduevent.attendance.exception.ApiErrorResponse;
import pl.eduevent.users.api.IAuth;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;

@Configuration(proxyBeanMethods = false)
class AttendanceSecurityConfig {

    @Bean
    @Order(2)
    SecurityFilterChain attendanceEndpoints(HttpSecurity http, IAuth auth, JsonMapper jsonMapper) throws Exception {
        var paths = PathPatternRequestMatcher.withDefaults();
        http.securityMatcher(paths.matcher("/api/attendance/**"))
                .cors(Customizer.withDefaults())
                .csrf(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(sessions -> sessions.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .securityContext(context -> context.securityContextRepository(new NullSecurityContextRepository()))
                .authorizeHttpRequests(rules -> rules.anyRequest().authenticated())
                .exceptionHandling(errors -> errors
                        .authenticationEntryPoint((req, res, ex) -> writeError(
                                req, res, jsonMapper, HttpStatus.UNAUTHORIZED,
                                "Wymagane są prawidłowe dane uwierzytelniające.", true))
                        .accessDeniedHandler((req, res, ex) -> writeError(
                                req, res, jsonMapper, HttpStatus.FORBIDDEN,
                                "Brak uprawnień do operacji.", false)))
                .addFilterBefore(new AttendanceBearerSessionFilter(auth, jsonMapper),
                        AnonymousAuthenticationFilter.class);
        return http.build();
    }

    private static void writeError(
            HttpServletRequest request,
            HttpServletResponse response,
            JsonMapper jsonMapper,
            HttpStatus status,
            String message,
            boolean includeBearerChallenge
    ) throws IOException {
        response.setStatus(status.value());
        if (includeBearerChallenge) {
            response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
        }
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        ApiErrorResponse body = ApiErrorResponse.of(
                status.value(),
                status.getReasonPhrase(),
                message,
                request.getRequestURI()
        );
        jsonMapper.writeValue(response.getOutputStream(), body);
    }
}
