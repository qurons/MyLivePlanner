package uz.mylive.planner.ai.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import uz.mylive.planner.ai.application.AiCoachService;
import uz.mylive.planner.ai.domain.AiConversation;
import uz.mylive.planner.ai.domain.AiSuggestion;
import uz.mylive.planner.shared.security.CurrentUser;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/ai")
public class AiController {

    private final AiCoachService aiService;

    public AiController(AiCoachService aiService) {
        this.aiService = aiService;
    }

    public record ChatRequest(UUID conversationId, @NotBlank String message) {}

    @PostMapping("/chat")
    public AiCoachService.ChatResponse chat(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ChatRequest req) {
        return aiService.chat(CurrentUser.id(jwt), CurrentUser.isPremium(jwt), req.conversationId(), req.message());
    }

    @PostMapping(value = "/chat/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter chatStream(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ChatRequest req) {
        AiCoachService.ChatResponse resp = aiService.chat(
                CurrentUser.id(jwt), CurrentUser.isPremium(jwt), req.conversationId(), req.message());
        SseEmitter emitter = new SseEmitter(15_000L);
        try {
            emitter.send(SseEmitter.event().name("message").data(resp));
            emitter.complete();
        } catch (IOException ex) {
            emitter.completeWithError(ex);
        }
        return emitter;
    }

    @GetMapping("/conversations")
    public List<AiConversation> getConversations(@AuthenticationPrincipal Jwt jwt) {
        return aiService.listConversations(CurrentUser.id(jwt));
    }

    public record DecomposeRequest(@NotBlank String goalStatement, Integer targetYear) {}

    @PostMapping("/goals/decompose")
    public AiSuggestion decompose(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody DecomposeRequest req) {
        int year = req.targetYear() != null ? req.targetYear() : 2030;
        return aiService.decomposeGoal(CurrentUser.id(jwt), CurrentUser.isPremium(jwt), req.goalStatement(), year);
    }

    public record ParseRequest(@NotBlank String text) {}

    @PostMapping("/parse")
    public AiSuggestion parse(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ParseRequest req) {
        return aiService.parseNaturalText(CurrentUser.id(jwt), CurrentUser.isPremium(jwt), req.text());
    }

    @PostMapping("/plans/week")
    public AiSuggestion planWeek(@AuthenticationPrincipal Jwt jwt) {
        return aiService.generateWeeklyPlan(CurrentUser.id(jwt), CurrentUser.isPremium(jwt));
    }

    @GetMapping("/suggestions")
    public List<AiSuggestion> pendingSuggestions(@AuthenticationPrincipal Jwt jwt) {
        return aiService.listPendingSuggestions(CurrentUser.id(jwt));
    }

    @PostMapping("/suggestions/{id}/accept")
    public Map<String, Object> accept(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return aiService.acceptSuggestion(CurrentUser.id(jwt), id);
    }

    @PostMapping("/suggestions/{id}/reject")
    public AiSuggestion reject(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return aiService.rejectSuggestion(CurrentUser.id(jwt), id);
    }

    @GetMapping("/usage")
    public AiCoachService.UsageQuota usage(@AuthenticationPrincipal Jwt jwt) {
        return aiService.getUsageQuota(CurrentUser.id(jwt), CurrentUser.isPremium(jwt));
    }

    public record VisionWizardRequest(List<String> answers) {}

    @PostMapping("/vision-wizard")
    public AiSuggestion visionWizard(@AuthenticationPrincipal Jwt jwt, @RequestBody VisionWizardRequest req) {
        return aiService.generateVisionWizard(CurrentUser.id(jwt), CurrentUser.isPremium(jwt),
                req.answers() != null ? req.answers() : List.of());
    }

    @PostMapping("/goals/{id}/smart-check")
    public Map<String, Object> smartCheck(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return aiService.smartCheckGoal(CurrentUser.id(jwt), CurrentUser.isPremium(jwt), id);
    }

    public record MissionWizardRequest(String familyNote, String friendNote, String colleagueNote) {}

    @PostMapping("/mission")
    public AiSuggestion mission(@AuthenticationPrincipal Jwt jwt, @RequestBody MissionWizardRequest req) {
        return aiService.generateMission(CurrentUser.id(jwt), CurrentUser.isPremium(jwt),
                req.familyNote(), req.friendNote(), req.colleagueNote());
    }

    public record OdysseyWizardRequest(String currentPath) {}

    @PostMapping("/odyssey")
    public AiSuggestion odyssey(@AuthenticationPrincipal Jwt jwt, @RequestBody OdysseyWizardRequest req) {
        return aiService.generateOdysseyPlans(CurrentUser.id(jwt), CurrentUser.isPremium(jwt), req.currentPath());
    }

    public record HabitDesignRequest(@NotBlank String goal, String time, String place) {}

    @PostMapping("/habits/design")
    public AiSuggestion designHabit(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody HabitDesignRequest req) {
        return aiService.designHabit(CurrentUser.id(jwt), CurrentUser.isPremium(jwt), req.goal(), req.time(), req.place());
    }

    @PostMapping("/reviews/{periodType}")
    public AiSuggestion reviewPeriod(@AuthenticationPrincipal Jwt jwt, @PathVariable String periodType) {
        return aiService.generatePeriodReview(CurrentUser.id(jwt), CurrentUser.isPremium(jwt), periodType);
    }

    public record FeedbackRequest(short rating) {}

    @PostMapping("/messages/{id}/feedback")
    public Map<String, Object> feedback(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id, @RequestBody FeedbackRequest req) {
        aiService.recordMessageFeedback(CurrentUser.id(jwt), id, req.rating());
        return Map.of("saved", true);
    }
}
