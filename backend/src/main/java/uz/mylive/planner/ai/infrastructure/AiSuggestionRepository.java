package uz.mylive.planner.ai.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.ai.domain.AiSuggestion;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AiSuggestionRepository extends JpaRepository<AiSuggestion, UUID> {
    List<AiSuggestion> findAllByUserIdAndStatusOrderByCreatedAtDesc(UUID userId, AiSuggestion.Status status);
    Optional<AiSuggestion> findByIdAndUserId(UUID id, UUID userId);
}
