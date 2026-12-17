package uz.mylive.planner.ai.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.ai.domain.AiMessage;

import java.util.List;
import java.util.UUID;

public interface AiMessageRepository extends JpaRepository<AiMessage, UUID> {
    List<AiMessage> findAllByConversationIdOrderByCreatedAtAsc(UUID conversationId);
}
