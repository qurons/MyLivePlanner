package uz.mylive.planner.journal.infrastructure;

import org.springframework.data.jpa.repository.JpaRepository;
import uz.mylive.planner.journal.domain.JournalEntry;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public interface JournalEntryRepository extends JpaRepository<JournalEntry, UUID> {
    List<JournalEntry> findAllByUserIdAndEntryDateBetweenAndDeletedAtIsNullOrderByEntryDateDesc(
            UUID userId, LocalDate from, LocalDate to);
    List<JournalEntry> findAllByUserIdAndDeletedAtIsNullOrderByEntryDateDesc(UUID userId);
}
