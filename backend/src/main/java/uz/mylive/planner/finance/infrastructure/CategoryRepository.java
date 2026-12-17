package uz.mylive.planner.finance.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import uz.mylive.planner.finance.domain.Category;

import java.util.List;
import java.util.UUID;

public interface CategoryRepository extends JpaRepository<Category, UUID> {

    @Query("SELECT c FROM Category c WHERE c.deletedAt IS NULL AND (c.userId IS NULL OR c.userId = :userId) ORDER BY c.type, c.name")
    List<Category> findAllVisibleForUser(@Param("userId") UUID userId);
}
