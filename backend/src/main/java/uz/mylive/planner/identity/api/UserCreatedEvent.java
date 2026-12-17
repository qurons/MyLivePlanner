package uz.mylive.planner.identity.api;

import java.util.UUID;

public record UserCreatedEvent(UUID userId, String locale) {
}
