package uz.mylive.planner.planning.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.planning.domain.Goal;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface GoalRepository extends JpaRepository<Goal, UUID> {
    List<Goal> findAllByUserIdAndDeletedAtIsNullOrderByCreatedAtDesc(UUID userId);
    List<Goal> findAllByUserIdAndParentIdAndDeletedAtIsNull(UUID userId, UUID parentId);
    Optional<Goal> findByIdAndUserIdAndDeletedAtIsNull(UUID id, UUID userId);

    /** Filters in SQL; a null filter matches everything. */
    @org.springframework.data.jpa.repository.Query("""
            select g from Goal g
            where g.userId = :userId and g.deletedAt is null
              and (:level is null or g.level = :level)
              and (:status is null or g.status = :status)
              and (:areaId is null or g.areaId = :areaId)
            order by g.createdAt desc
            """)
    List<Goal> search(@org.springframework.data.repository.query.Param("userId") UUID userId,
                      @org.springframework.data.repository.query.Param("level") Goal.Level level,
                      @org.springframework.data.repository.query.Param("status") Goal.Status status,
                      @org.springframework.data.repository.query.Param("areaId") UUID areaId);
}
