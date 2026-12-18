package uz.mylive.planner.planning.web;

import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;
import uz.mylive.planner.planning.application.CalendarFeedService;

import java.util.Map;
import java.util.UUID;

/**
 * Calendar subscription: POST creates (or replaces) the private link, DELETE turns it off, and the
 * public GET serves the ICS to calendar apps, which cannot send a token header.
 */
@RestController
public class CalendarFeedController {

    private final CalendarFeedService feeds;

    public CalendarFeedController(CalendarFeedService feeds) {
        this.feeds = feeds;
    }

    @PostMapping("/api/v1/calendar-feed")
    public Map<String, String> create(@AuthenticationPrincipal Jwt jwt) {
        String token = feeds.rotate(UUID.fromString(jwt.getSubject()));
        String url = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path("/api/v1/calendar-feed/{token}.ics").buildAndExpand(token).toUriString();
        return Map.of("url", url, "webcalUrl", url.replaceFirst("^https?://", "webcal://"));
    }

    @DeleteMapping("/api/v1/calendar-feed")
    public ResponseEntity<Void> revoke(@AuthenticationPrincipal Jwt jwt) {
        feeds.revoke(UUID.fromString(jwt.getSubject()));
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/api/v1/calendar-feed/{token}.ics")
    public ResponseEntity<String> feed(@PathVariable String token) {
        return feeds.render(token)
                .map(ics -> ResponseEntity.ok()
                        .contentType(new MediaType("text", "calendar", java.nio.charset.StandardCharsets.UTF_8))
                        .cacheControl(CacheControl.noStore())
                        .header("X-Robots-Tag", "noindex")
                        .body(ics))
                .orElseGet(() -> ResponseEntity.notFound().build());
    }
}
