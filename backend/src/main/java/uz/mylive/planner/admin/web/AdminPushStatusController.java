package uz.mylive.planner.admin.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import uz.mylive.planner.admin.infrastructure.AdminPushStatusQuery;
import uz.mylive.planner.admin.infrastructure.AdminPushStatusQuery.UserPushStatus;
import uz.mylive.planner.shared.error.ApiException;
import uz.mylive.planner.shared.error.ErrorCode;

import java.time.Instant;
import java.util.List;

/** Read-only per-user push notification status (USERS_READ, guarded in AdminSecurityConfig). */
@RestController
@RequestMapping("/api/admin/v1/push")
public class AdminPushStatusController {

    static final int MAX_LIMIT = 200;

    private final AdminPushStatusQuery query;

    public AdminPushStatusController(AdminPushStatusQuery query) {
        this.query = query;
    }

    @GetMapping("/users")
    public List<UserPushStatus> users(@RequestParam(defaultValue = "50") int limit,
                                      @RequestParam(required = false) String q) {
        if (limit < 1 || limit > MAX_LIMIT) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "limit must be between 1 and " + MAX_LIMIT);
        }
        if (q != null && q.length() > 255) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "q is too long");
        }
        return query.list(q, limit, Instant.now());
    }
}
