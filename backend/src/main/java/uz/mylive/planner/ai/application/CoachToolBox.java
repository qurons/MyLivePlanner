package uz.mylive.planner.ai.application;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.stereotype.Component;
import uz.mylive.planner.finance.api.FinanceApi;
import uz.mylive.planner.planning.api.PlanningApi;
import uz.mylive.planner.profile.api.ProfileApi;

import java.util.List;
import java.util.UUID;

/**
 * Spring AI @Tool definitions scoped strictly to the authenticated userId (TZ 6.2 & 6.3).
 */
@Component
public class CoachToolBox {

    private final ProfileApi profileApi;
    private final PlanningApi planningApi;
    private final FinanceApi financeApi;

    public CoachToolBox(ProfileApi profileApi, PlanningApi planningApi, FinanceApi financeApi) {
        this.profileApi = profileApi;
        this.planningApi = planningApi;
        this.financeApi = financeApi;
    }

    public UserTools scopedFor(UUID userId) {
        return new UserTools(userId, profileApi, planningApi, financeApi);
    }

    public static class UserTools {
        private final UUID userId;
        private final ProfileApi profileApi;
        private final PlanningApi planningApi;
        private final FinanceApi financeApi;

        UserTools(UUID userId, ProfileApi profileApi, PlanningApi planningApi, FinanceApi financeApi) {
            this.userId = userId;
            this.profileApi = profileApi;
            this.planningApi = planningApi;
            this.financeApi = financeApi;
        }

        @Tool(description = "Get user's profile summary, life areas, roles, and mission statement.")
        public ProfileApi.ProfileSummary getUserContext() {
            return profileApi.getSummary(userId);
        }

        @Tool(description = "List user's active goals with progress and due dates.")
        public List<PlanningApi.GoalSummary> listGoals() {
            return planningApi.listActiveGoals(userId);
        }

        @Tool(description = "List user's habits and current streaks.")
        public List<PlanningApi.HabitSummary> getHabitStats() {
            return planningApi.listHabits(userId);
        }

        @Tool(description = "Get user's monthly finance summary if AI finance consent is enabled.")
        public Object getFinanceSummary() {
            if (!profileApi.hasAiFinanceConsent(userId)) {
                return "AI finance consent is disabled for this user.";
            }
            return financeApi.getMonthlySummary(userId);
        }
    }
}
