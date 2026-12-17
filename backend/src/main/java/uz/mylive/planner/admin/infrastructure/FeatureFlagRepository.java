package uz.mylive.planner.admin.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.admin.domain.FeatureFlag;

public interface FeatureFlagRepository extends JpaRepository<FeatureFlag, String> {
}
