package uz.mylive.planner.analytics.web;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import uz.mylive.planner.analytics.application.AnalyticsService;
import uz.mylive.planner.shared.security.CurrentUser;

/**
 * Marks a signed-in app user active for the day after a successful API call. This is the only activity
 * signal: no path, screen or payload is stored.
 */
@Configuration
public class ActivityTrackingConfig implements WebMvcConfigurer {

    private static final Logger log = LoggerFactory.getLogger(ActivityTrackingConfig.class);

    private final AnalyticsService analytics;

    public ActivityTrackingConfig(AnalyticsService analytics) {
        this.analytics = analytics;
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(new HandlerInterceptor() {
            @Override
            public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex) {
                if (ex != null || response.getStatus() >= 400) {
                    return;
                }
                Authentication auth = SecurityContextHolder.getContext().getAuthentication();
                if (auth == null || !(auth.getPrincipal() instanceof Jwt jwt)) {
                    return;
                }
                try {
                    analytics.markActive(CurrentUser.id(jwt));
                } catch (RuntimeException e) {
                    // Analytics must never break a user request.
                    log.debug("could not record activity", e);
                }
            }
        }).addPathPatterns("/api/v1/**");
    }
}
