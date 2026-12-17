package uz.mylive.planner.identity.infrastructure;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import uz.mylive.planner.identity.domain.User;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {

    Optional<User> findByPhoneAndDeletedAtIsNull(String phone);

    Optional<User> findByGoogleSubAndDeletedAtIsNull(String googleSub);

    long countByStatusAndDeletedAtIsNull(User.Status status);

    @Query("""
            SELECT u FROM User u
            WHERE u.deletedAt IS NULL
              AND (:status IS NULL OR u.status = :status)
              AND (:plan IS NULL OR u.plan = :plan)
              AND (:q IS NULL OR LOWER(COALESCE(u.phone, '')) LIKE LOWER(CONCAT('%', :q, '%'))
                   OR LOWER(COALESCE(u.email, '')) LIKE LOWER(CONCAT('%', :q, '%')))
            ORDER BY u.createdAt DESC
            """)
    List<User> search(
            @Param("q") String q,
            @Param("status") User.Status status,
            @Param("plan") User.Plan plan,
            Pageable pageable
    );
}
