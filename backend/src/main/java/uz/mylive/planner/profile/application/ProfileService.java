package uz.mylive.planner.profile.application;

import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.mylive.planner.identity.api.UserCreatedEvent;
import uz.mylive.planner.profile.api.ProfileApi;
import uz.mylive.planner.profile.domain.LifeArea;
import uz.mylive.planner.profile.domain.LifeDashboardScore;
import uz.mylive.planner.profile.domain.LifeWheelScore;
import uz.mylive.planner.profile.domain.MissionStatement;
import uz.mylive.planner.profile.domain.UserProfile;
import uz.mylive.planner.profile.domain.UserRole;
import uz.mylive.planner.profile.infrastructure.LifeAreaRepository;
import uz.mylive.planner.profile.infrastructure.LifeDashboardScoreRepository;
import uz.mylive.planner.profile.infrastructure.LifeWheelScoreRepository;
import uz.mylive.planner.profile.infrastructure.MissionStatementRepository;
import uz.mylive.planner.profile.infrastructure.UserProfileRepository;
import uz.mylive.planner.profile.infrastructure.UserRoleRepository;
import uz.mylive.planner.shared.error.ApiException;
import uz.mylive.planner.shared.error.ErrorCode;
import uz.mylive.planner.shared.security.AesGcmEncryptor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Service
public class ProfileService implements ProfileApi {

    private final UserProfileRepository profileRepo;
    private final LifeAreaRepository areaRepo;
    private final LifeWheelScoreRepository wheelRepo;
    private final UserRoleRepository roleRepo;
    private final LifeDashboardScoreRepository dashboardRepo;
    private final MissionStatementRepository missionRepo;
    private final AesGcmEncryptor encryptor;

    public ProfileService(
            UserProfileRepository profileRepo,
            LifeAreaRepository areaRepo,
            LifeWheelScoreRepository wheelRepo,
            UserRoleRepository roleRepo,
            LifeDashboardScoreRepository dashboardRepo,
            MissionStatementRepository missionRepo,
            AesGcmEncryptor encryptor
    ) {
        this.profileRepo = profileRepo;
        this.areaRepo = areaRepo;
        this.wheelRepo = wheelRepo;
        this.roleRepo = roleRepo;
        this.dashboardRepo = dashboardRepo;
        this.missionRepo = missionRepo;
        this.encryptor = encryptor;
    }

    @EventListener
    @Transactional
    public void onUserCreated(UserCreatedEvent event) {
        if (profileRepo.findByUserIdAndDeletedAtIsNull(event.userId()).isPresent()) {
            return;
        }
        String locale = normalizeLocale(event.locale());
        UserProfile profile = new UserProfile();
        profile.setUserId(event.userId());
        profile.setLocale(locale);
        LocaleDefaults defaults = LocaleDefaults.from(event.locale());
        profile.setTimezone(defaults.timezone());
        profile.setBaseCurrency(defaults.currency());
        profileRepo.save(profile);

        List<String> codes = List.of("HEALTH", "FAMILY", "CAREER", "FINANCE", "EDUCATION", "SPIRITUALITY", "HOBBY", "COMMUNITY");
        List<String> names = List.of("Salomatlik", "Oila va munosabatlar", "Karyera / Biznes", "Moliya",
                "Taʼlim va oʻsish", "Maʼnaviyat", "Dam olish va hobbi", "Jamiyat");
        for (int i = 0; i < codes.size(); i++) {
            LifeArea area = new LifeArea();
            area.setUserId(event.userId());
            area.setCode(codes.get(i));
            area.setName(names.get(i));
            area.setSortOrder(i);
            areaRepo.save(area);
        }
    }

    public UserProfile getOrCreateProfile(UUID userId) {
        return profileRepo.findByUserIdAndDeletedAtIsNull(userId).orElseGet(() -> {
            UserProfile created = new UserProfile();
            created.setUserId(userId);
            return profileRepo.save(created);
        });
    }

    @Transactional
    public UserProfile updateProfile(UUID userId, ProfilePatch patch) {
        UserProfile p = getOrCreateProfile(userId);
        if (patch.name() != null) p.setName(patch.name().trim());
        if (patch.birthYear() != null) p.setBirthYear(patch.birthYear());
        if (patch.locale() != null) p.setLocale(normalizeLocale(patch.locale()));
        if (patch.timezone() != null) {
            String tz = patch.timezone().trim();
            try {
                p.setTimezone(java.time.ZoneId.of(tz).getId());
            } catch (java.time.DateTimeException ex) {
                throw new ApiException(ErrorCode.VALIDATION_ERROR, "Unknown time zone: " + tz);
            }
        }
        if (patch.baseCurrency() != null) {
            String currency = patch.baseCurrency().trim().toUpperCase();
            if (!uz.mylive.planner.shared.domain.Money.isSupported(currency)) {
                throw new ApiException(ErrorCode.VALIDATION_ERROR, "Unknown ISO 4217 currency: " + currency);
            }
            p.setBaseCurrency(currency);
        }
        if (patch.weekStart() != null) p.setWeekStart(patch.weekStart().trim().toUpperCase());
        if (patch.coachStyle() != null) p.setCoachStyle(patch.coachStyle().trim().toUpperCase());
        if (patch.aiFinanceConsent() != null) {
            p.setAiFinanceConsent(patch.aiFinanceConsent());
            if (patch.aiFinanceConsent() && p.getAiConsentGivenAt() == null) {
                p.setAiConsentGivenAt(Instant.now());
            }
        }
        if (patch.onboardingDone() != null) p.setOnboardingDone(patch.onboardingDone());
        return profileRepo.save(p);
    }

    public List<LifeArea> getLifeAreas(UUID userId) {
        return areaRepo.findAllByUserIdAndDeletedAtIsNullOrderBySortOrderAsc(userId);
    }

    @Transactional
    public List<LifeArea> replaceLifeAreas(UUID userId, List<LifeAreaInput> inputs) {
        List<LifeArea> existing = areaRepo.findAllByUserIdAndDeletedAtIsNullOrderBySortOrderAsc(userId);
        existing.forEach(LifeArea::softDelete);
        areaRepo.saveAll(existing);

        List<LifeArea> created = new ArrayList<>();
        for (int i = 0; i < inputs.size(); i++) {
            LifeAreaInput in = inputs.get(i);
            LifeArea area = new LifeArea();
            area.setUserId(userId);
            area.setCode(in.code() != null ? in.code().toUpperCase() : "CUSTOM_" + i);
            area.setName(in.name());
            area.setIcon(in.icon() != null ? in.icon() : "compass");
            area.setColor(in.color() != null ? in.color() : "#1F7A6B");
            area.setSortOrder(i);
            created.add(areaRepo.save(area));
        }
        return created;
    }

    @Transactional
    public List<LifeWheelScore> recordLifeWheel(UUID userId, List<WheelEntryInput> entries) {
        Instant now = Instant.now();
        return entries.stream().map(entry -> {
            if (entry.score() < 1 || entry.score() > 10) {
                throw new ApiException(ErrorCode.VALIDATION_ERROR, "Score must be between 1 and 10");
            }
            LifeWheelScore score = new LifeWheelScore();
            score.setUserId(userId);
            score.setAreaId(entry.areaId());
            score.setScore(entry.score());
            score.setAssessedAt(now);
            return wheelRepo.save(score);
        }).toList();
    }

    public List<LifeWheelScore> getLifeWheelHistory(UUID userId) {
        return wheelRepo.findAllByUserIdAndDeletedAtIsNullOrderByAssessedAtDesc(userId);
    }

    public List<UserRole> getRoles(UUID userId) {
        return roleRepo.findAllByUserIdAndDeletedAtIsNullOrderBySortOrderAsc(userId);
    }

    @Transactional
    public List<UserRole> replaceRoles(UUID userId, List<RoleInput> inputs) {
        if (inputs.size() > 7) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Maximum 7 roles recommended");
        }
        List<UserRole> existing = roleRepo.findAllByUserIdAndDeletedAtIsNullOrderBySortOrderAsc(userId);
        existing.forEach(UserRole::softDelete);
        roleRepo.saveAll(existing);

        List<UserRole> saved = new ArrayList<>();
        for (int i = 0; i < inputs.size(); i++) {
            RoleInput in = inputs.get(i);
            UserRole role = new UserRole();
            role.setUserId(userId);
            role.setName(in.name());
            role.setIcon(in.icon() != null ? in.icon() : "user");
            role.setSortOrder(i);
            saved.add(roleRepo.save(role));
        }
        return saved;
    }

    @Transactional
    public LifeDashboardScore recordLifeDashboard(UUID userId, int health, int work, int play, int love) {
        for (int s : new int[]{health, work, play, love}) {
            if (s < 0 || s > 100) {
                throw new ApiException(ErrorCode.VALIDATION_ERROR, "Score must be 0..100");
            }
        }
        LifeDashboardScore row = new LifeDashboardScore();
        row.setUserId(userId);
        row.setHealth(health);
        row.setWork(work);
        row.setPlay(play);
        row.setLove(love);
        row.setAssessedAt(Instant.now());
        return dashboardRepo.save(row);
    }

    public List<LifeDashboardScore> getLifeDashboardHistory(UUID userId) {
        return dashboardRepo.findAllByUserIdAndDeletedAtIsNullOrderByAssessedAtDesc(userId);
    }

    @Transactional
    public MissionStatement saveMission(UUID userId, String text, List<String> coreValues, String notes) {
        int nextRev = missionRepo.findTopByUserIdAndDeletedAtIsNullOrderByRevisionDesc(userId)
                .map(m -> m.getRevision() + 1)
                .orElse(1);
        MissionStatement m = new MissionStatement();
        m.setUserId(userId);
        m.setText(text);
        m.setCoreValues(coreValues != null ? new ArrayList<>(coreValues) : new ArrayList<>());
        m.setEulogyAnswersEnc(encryptor.encrypt(notes));
        m.setRevision(nextRev);
        return missionRepo.save(m);
    }

    public MissionStatement getLatestMission(UUID userId) {
        return missionRepo.findTopByUserIdAndDeletedAtIsNullOrderByRevisionDesc(userId).orElse(null);
    }

    @Override
    public ProfileSummary getSummary(UUID userId) {
        UserProfile p = getOrCreateProfile(userId);
        MissionStatement m = getLatestMission(userId);
        return new ProfileSummary(
                userId, p.getName(), p.getLocale(), p.getTimezone(), p.getBaseCurrency(),
                p.getCoachStyle(), p.isAiFinanceConsent(),
                getLifeAreas(userId).stream().map(LifeArea::getName).toList(),
                getRoles(userId).stream().map(UserRole::getName).toList(),
                m != null ? m.getText() : null
        );
    }

    @Override
    public boolean ownsRole(UUID userId, UUID roleId) {
        return roleRepo.findById(roleId).filter(r -> userId.equals(r.getUserId()) && !r.isDeleted()).isPresent();
    }

    @Override
    public boolean ownsLifeArea(UUID userId, UUID areaId) {
        return areaRepo.findById(areaId).filter(a -> userId.equals(a.getUserId()) && !a.isDeleted()).isPresent();
    }

    @Override
    public String getBaseCurrency(UUID userId) {
        return getOrCreateProfile(userId).getBaseCurrency();
    }

    @Override
    public String getLocale(UUID userId) {
        return getOrCreateProfile(userId).getLocale();
    }

    @Override
    public boolean hasAiFinanceConsent(UUID userId) {
        return getOrCreateProfile(userId).isAiFinanceConsent();
    }

    public record ProfilePatch(
            String name, Integer birthYear, String locale, String timezone,
            String baseCurrency, String weekStart, String coachStyle,
            Boolean aiFinanceConsent, Boolean onboardingDone
    ) {}

    public record LifeAreaInput(String code, String name, String icon, String color) {}
    public record WheelEntryInput(UUID areaId, int score) {}
    public record RoleInput(String name, String icon) {}

    private String normalizeLocale(String locale) {
        if (locale == null) return "uz-Latn";
        String lower = locale.toLowerCase();
        if (lower.startsWith("ru")) return "ru";
        if (lower.startsWith("en")) return "en";
        return "uz-Latn";
    }
}
