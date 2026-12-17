package uz.mylive.planner.admin.web;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import uz.mylive.planner.admin.application.AdminService;
import uz.mylive.planner.admin.domain.SupportTicket;
import uz.mylive.planner.shared.security.CurrentUser;

import java.util.List;

@RestController
@RequestMapping("/api/v1/support/tickets")
public class SupportController {

    private final AdminService adminService;

    public SupportController(AdminService adminService) {
        this.adminService = adminService;
    }

    public record CreateTicketRequest(@NotBlank String subject, @NotBlank String message) {}

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public SupportTicket create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateTicketRequest req) {
        return adminService.createTicket(CurrentUser.id(jwt), req.subject(), req.message());
    }

    @GetMapping
    public List<SupportTicket> myTickets(@AuthenticationPrincipal Jwt jwt) {
        return adminService.listUserTickets(CurrentUser.id(jwt));
    }
}
