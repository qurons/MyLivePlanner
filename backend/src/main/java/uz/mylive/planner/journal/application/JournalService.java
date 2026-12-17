package uz.mylive.planner.journal.application;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.mylive.planner.journal.domain.JournalEntry;
import uz.mylive.planner.journal.infrastructure.JournalEntryRepository;
import uz.mylive.planner.shared.error.ApiException;
import uz.mylive.planner.shared.error.ErrorCode;
import uz.mylive.planner.shared.security.AesGcmEncryptor;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@Service
public class JournalService {

    public record JournalView(UUID id, LocalDate entryDate, Short mood, String content, String gratitude) {}

    private final JournalEntryRepository repo;
    private final AesGcmEncryptor encryptor;

    public JournalService(JournalEntryRepository repo, AesGcmEncryptor encryptor) {
        this.repo = repo;
        this.encryptor = encryptor;
    }

    public List<JournalView> list(UUID userId, LocalDate from, LocalDate to) {
        List<JournalEntry> entries = (from != null && to != null)
                ? repo.findAllByUserIdAndEntryDateBetweenAndDeletedAtIsNullOrderByEntryDateDesc(userId, from, to)
                : repo.findAllByUserIdAndDeletedAtIsNullOrderByEntryDateDesc(userId);
        return entries.stream().map(this::toView).toList();
    }

    @Transactional
    public JournalView create(UUID userId, LocalDate entryDate, Short mood, String content, String gratitude) {
        if (mood != null && (mood < 1 || mood > 5)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Kayfiyat 1 dan 5 gacha boʻlishi kerak");
        }
        JournalEntry entry = new JournalEntry();
        entry.setUserId(userId);
        entry.setEntryDate(entryDate != null ? entryDate : LocalDate.now());
        entry.setMood(mood);
        entry.setContentEnc(encryptor.encrypt(content));
        entry.setGratitudeEnc(encryptor.encrypt(gratitude));
        return toView(repo.save(entry));
    }

    private JournalView toView(JournalEntry e) {
        return new JournalView(
                e.getId(),
                e.getEntryDate(),
                e.getMood(),
                encryptor.decrypt(e.getContentEnc()),
                encryptor.decrypt(e.getGratitudeEnc())
        );
    }
}
