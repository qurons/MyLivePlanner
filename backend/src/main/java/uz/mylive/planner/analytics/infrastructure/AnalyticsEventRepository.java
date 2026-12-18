package uz.mylive.planner.analytics.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import uz.mylive.planner.analytics.domain.AnalyticsEvent;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface AnalyticsEventRepository extends JpaRepository<AnalyticsEvent, UUID> {
    long countByName(String name);

    long countByNameAndOccurredAtAfter(String name, Instant after);

    List<AnalyticsEvent> findAllByNameAndOccurredAtBetween(String name, Instant from, Instant to);

    @Query("select distinct e.userId from AnalyticsEvent e where e.name = :name and e.userId in :users")
    List<UUID> findUsersWithEvent(@Param("name") String name, @Param("users") java.util.Collection<UUID> users);

    @Modifying
    @Query("delete from AnalyticsEvent e where e.occurredAt < :before")
    int deleteOlderThan(@Param("before") Instant before);
}
