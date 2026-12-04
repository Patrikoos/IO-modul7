package pl.eduevent.users.web;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.context.NullSecurityContextRepository;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.security.web.util.matcher.RequestMatcher;
import pl.eduevent.users.api.IAuth;
import pl.eduevent.users.api.Role;

@Configuration(proxyBeanMethods = false)
class AccountHttpSecurity {
    @Bean
    @Order(1)
    SecurityFilterChain accountEndpoints(HttpSecurity http, IAuth auth, AccountProblems errors,
                                         Environment environment) throws Exception {
        var paths = PathPatternRequestMatcher.withDefaults();
        RequestMatcher publicPosts = new OrRequestMatcher(
                paths.matcher(HttpMethod.POST, "/api/v1/auth/register"),
                paths.matcher(HttpMethod.POST, "/api/v1/auth/login"));
        RequestMatcher admin = new OrRequestMatcher(
                paths.matcher("/api/v1/admin/users"),
                paths.matcher("/api/v1/admin/users/{userId}"),
                paths.matcher("/api/v1/admin/users/{userId}/login"),
                paths.matcher("/api/v1/admin/users/{userId}/password"),
                paths.matcher("/api/v1/admin/users/{userId}/role"));
        RequestMatcher eventRoutes = paths.matcher("/api/events/**");
        RequestMatcher attendanceRoutes = paths.matcher("/api/attendance/**");
        RequestMatcher eventDetails = paths.matcher(HttpMethod.GET, "/api/events/{id}");
        RequestMatcher myEvents = paths.matcher(HttpMethod.GET, "/api/events/my");
        RequestMatcher publicEventDetails = request -> eventDetails.matches(request) && !myEvents.matches(request);
        boolean demoMode = environment.matchesProfiles("dev & !standalone")
                && environment.getProperty("eduevent.dev.stub-auth", Boolean.class, false);
        RequestMatcher publicEvents = new OrRequestMatcher(
                paths.matcher(HttpMethod.GET, "/api/events"), publicEventDetails);
        RequestMatcher optionalBearer = demoMode ? eventRoutes : publicEvents;
        http.securityMatcher(new OrRequestMatcher(publicPosts, admin, eventRoutes, attendanceRoutes,
                        paths.matcher("/api/v1/auth/logout"), paths.matcher("/api/v1/users/me"),
                        paths.matcher("/api/v1/users/me/login"), paths.matcher("/api/v1/users/me/password")))
                .cors(Customizer.withDefaults())
                .csrf(AbstractHttpConfigurer::disable)
                .requestCache(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                .sessionManagement(sessions -> sessions.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .securityContext(context -> context.securityContextRepository(new NullSecurityContextRepository()))
                .authorizeHttpRequests(rules -> rules.requestMatchers(publicPosts).permitAll()
                        .requestMatchers(optionalBearer).permitAll()
                        .requestMatchers(admin).hasRole(Role.ADMIN.name())
                        .anyRequest().authenticated())
                .exceptionHandling(errorsConfig -> errorsConfig
                        .authenticationEntryPoint((req, res, ex) -> errors.writeUnauthorized(res))
                        .accessDeniedHandler((req, res, ex) -> errors.writeForbidden(res)))
                .addFilterBefore(new BearerSessionFilter(auth, publicPosts, optionalBearer, errors),
                        AnonymousAuthenticationFilter.class);
        return http.build();
    }
}
