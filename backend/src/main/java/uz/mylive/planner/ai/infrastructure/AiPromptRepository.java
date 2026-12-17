package uz.mylive.planner.ai.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.ai.domain.AiPrompt;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AiPromptRepository extends JpaRepository<AiPrompt, UUID> {
    List<AiPrompt> findAllByOrderByPromptKeyAscVersionDesc();
    Optional<AiPrompt> findTopByPromptKeyAndLocaleAndActiveTrueOrderByVersionDesc(String promptKey, String locale);
}
