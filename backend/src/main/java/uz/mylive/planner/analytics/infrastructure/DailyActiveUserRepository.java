package uz.mylive.planner.analytics.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import uz.mylive.planner.analytics.domain.DailyActiveUser;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface DailyActiveUserRepository extends JpaRepository<DailyActiveUser, DailyActiveUser.Key> {

    @Query("select count(distinct d.id.userId) from DailyActiveUser d where d.id.day >= :from and d.id.day <= :to")
    long countDistinctUsers(@Param("from") LocalDate from, @Param("to") LocalDate to);

    @Query("select d from DailyActiveUser d where d.id.userId in :users and d.id.day >= :from")
    List<DailyActiveUser> findByUsersSince(@Param("users") Collection<UUID> users, @Param("from") LocalDate from);

    @Modifying
    @Query("delete from DailyActiveUser d where d.id.day < :before")
    int deleteOlderThan(@Param("before") LocalDate before);
}
