package uz.mylive.planner.journal.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import uz.mylive.planner.journal.application.JournalService;
import uz.mylive.planner.shared.security.CurrentUser;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/journal")
public class JournalController {

    private final JournalService journalService;

    public JournalController(JournalService journalService) {
        this.journalService = journalService;
    }

    @GetMapping
    public List<JournalService.JournalView> list(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        return journalService.list(CurrentUser.id(jwt), from, to);
    }

    public record JournalRequest(LocalDate entryDate, Short mood, @NotBlank String content, String gratitude) {}

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public JournalService.JournalView create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody JournalRequest req) {
        return journalService.create(CurrentUser.id(jwt), req.entryDate(), req.mood(), req.content(), req.gratitude());
    }
}
