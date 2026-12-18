package uz.mylive.planner.ai.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.ai.domain.AiPrompt;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface AiPromptRepository extends JpaRepository<AiPrompt, UUID> {
    List<AiPrompt> findAllByOrderByPromptKeyAscVersionDesc();

    @org.springframework.data.jpa.repository.Query("select coalesce(max(p.version), 0) from AiPrompt p where p.promptKey = :key and p.locale = :locale")
    int maxVersion(@org.springframework.data.repository.query.Param("key") String promptKey,
                   @org.springframework.data.repository.query.Param("locale") String locale);
    Optional<AiPrompt> findTopByPromptKeyAndLocaleAndActiveTrueOrderByVersionDesc(String promptKey, String locale);
}
