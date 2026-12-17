package uz.mylive.planner.admin.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.admin.domain.SupportTicket;

import java.util.List;
import java.util.UUID;

public interface SupportTicketRepository extends JpaRepository<SupportTicket, UUID> {
    List<SupportTicket> findAllByOrderByCreatedAtDesc();
    List<SupportTicket> findAllByUserIdOrderByCreatedAtDesc(UUID userId);
}
