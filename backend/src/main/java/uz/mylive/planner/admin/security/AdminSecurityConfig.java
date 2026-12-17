package uz.mylive.planner.admin.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.preauth.AbstractPreAuthenticatedProcessingFilter;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Set;

/**
 * Admin API security, separate from the user API chain:
 * - the session token is read only from the httpOnly {@value AdminSessionTokens#COOKIE} cookie
 *   (an Authorization header is ignored), and verified with the admin key and audience;
 * - state-changing requests must carry {@value #CSRF_HEADER}, which a cross-site form cannot send;
 * - every admin action needs the TOTP-verified authority; only sign-in, sign-out, the session
 *   probe and MFA enrollment work before it.
 */
@Configuration
public class AdminSecurityConfig {

    public static final String CSRF_HEADER = "X-Admin-Request";
    private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS");

    @Bean
    @Order(1)
    public SecurityFilterChain adminSecurityFilterChain(HttpSecurity http, AdminSessionTokens tokens,
                                                        JwtAuthenticationConverter jwtAuthenticationConverter,
                                                        CorsConfigurationSource corsConfigurationSource) throws Exception {
        return http
                .securityMatcher("/api/admin/**")
                .csrf(AbstractHttpConfigurer::disable) // replaced by the custom-header check below
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(new CustomHeaderCsrfFilter(), AbstractPreAuthenticatedProcessingFilter.class)
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/api/admin/v1/auth/login", "/api/admin/v1/auth/logout").permitAll()
                        .requestMatchers("/api/admin/v1/auth/me", "/api/admin/v1/auth/mfa/**")
                        .hasAuthority(AdminSessionTokens.AUTHORITY_ADMIN)
                        .anyRequest().hasAuthority(AdminSessionTokens.AUTHORITY_MFA)
                )
                .oauth2ResourceServer(oauth2 -> oauth2
                        .bearerTokenResolver(cookieTokenResolver())
                        .jwt(jwt -> jwt.decoder(tokens.decoder()).jwtAuthenticationConverter(jwtAuthenticationConverter))
                )
                .build();
    }

    static BearerTokenResolver cookieTokenResolver() {
        return request -> {
            Cookie[] cookies = request.getCookies();
            if (cookies == null) return null;
            for (Cookie c : cookies) {
                if (AdminSessionTokens.COOKIE.equals(c.getName()) && !c.getValue().isBlank()) return c.getValue();
            }
            return null;
        };
    }

    static final class CustomHeaderCsrfFilter extends OncePerRequestFilter {
        @Override
        protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
                throws ServletException, IOException {
            if (!SAFE_METHODS.contains(req.getMethod()) && !"1".equals(req.getHeader(CSRF_HEADER))) {
                res.setStatus(HttpServletResponse.SC_FORBIDDEN);
                res.setContentType("application/json");
                res.getWriter().write("{\"code\":\"FORBIDDEN\",\"message\":\"Missing " + CSRF_HEADER + " header\"}");
                return;
            }
            chain.doFilter(req, res);
        }
    }
}
