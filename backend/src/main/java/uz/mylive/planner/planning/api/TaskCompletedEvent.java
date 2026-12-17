package uz.mylive.planner.planning.api;

import java.util.UUID;

public record TaskCompletedEvent(UUID userId, UUID taskId, UUID goalId) {
}
