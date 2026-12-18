package uz.mylive.planner.shared.error;

import org.springframework.http.HttpStatus;

/**
 * Standard machine-readable error codes localized into uz-Latn, ru, and en.
 */
public enum ErrorCode {

    VALIDATION_ERROR(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR",
            "Kiritilgan maʼlumotlar notoʻgʻri", "Некорректные входные данные", "Invalid input data"),
    UNAUTHORIZED(HttpStatus.UNAUTHORIZED, "UNAUTHORIZED",
            "Avtorizatsiya talab qilinadi", "Требуется авторизация", "Authentication required"),
    FORBIDDEN(HttpStatus.FORBIDDEN, "FORBIDDEN",
            "Ruxsat yoʻq", "Доступ запрещён", "Access denied"),
    NOT_FOUND(HttpStatus.NOT_FOUND, "NOT_FOUND",
            "Maʼlumot topilmadi", "Запись не найдена", "Resource not found"),
    CONFLICT(HttpStatus.CONFLICT, "CONFLICT",
            "Maʼlumotlar ziddiyati", "Конфликт данных", "Resource conflict"),
    OTP_INVALID(HttpStatus.BAD_REQUEST, "OTP_INVALID",
            "Tasdiqlash kodi notoʻgʻri yoki muddati tugagan", "Код неверный или истёк", "OTP code is invalid or expired"),
    OTP_RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "OTP_RATE_LIMITED",
            "Juda koʻp soʻrov yuborildi. Birozdan keyin urinib koʻring", "Слишком много запросов", "Too many OTP requests"),
    RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMITED",
            "Juda koʻp soʻrov yuborildi. Birozdan keyin urinib koʻring", "Слишком много запросов, попробуйте позже", "Too many requests, try again later"),
    TOKEN_REUSE_DETECTED(HttpStatus.UNAUTHORIZED, "TOKEN_REUSE_DETECTED",
            "Sessiya xavfsizlik sababli yopildi", "Сессия завершена по соображениям безопасности", "Session revoked due to token reuse"),
    AI_LIMIT_REACHED(HttpStatus.TOO_MANY_REQUESTS, "AI_LIMIT_REACHED",
            "AI limiti tugadi", "Лимит AI исчерпан", "AI limit reached"),
    PLAN_LIMIT_REACHED(HttpStatus.PAYMENT_REQUIRED, "PLAN_LIMIT_REACHED",
            "Bepul tarif limiti tugadi", "Лимит бесплатного тарифа исчерпан", "Free plan limit reached"),
    FEATURE_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "FEATURE_UNAVAILABLE",
            "Bu imkoniyat hozircha mavjud emas", "Функция временно недоступна", "This feature is not available"),
    MFA_REQUIRED(HttpStatus.UNAUTHORIZED, "MFA_REQUIRED",
            "Ikki bosqichli tasdiqlash kodi kerak", "Требуется код двухфакторной аутентификации", "Two-factor code required"),
    PURCHASE_INVALID(HttpStatus.PAYMENT_REQUIRED, "PURCHASE_INVALID",
            "Xarid tasdiqlanmadi", "Покупка не подтверждена", "The purchase could not be verified"),
    AI_CONSENT_REQUIRED(HttpStatus.FORBIDDEN, "AI_CONSENT_REQUIRED",
            "Moliyaviy maʼlumotlarni AI ga berishga rozilik yoqilmagan", "Требуется согласие на доступ AI к финансам", "AI finance consent required");

    private final HttpStatus status;
    private final String code;
    private final String titleUz;
    private final String titleRu;
    private final String titleEn;

    ErrorCode(HttpStatus status, String code, String titleUz, String titleRu, String titleEn) {
        this.status = status;
        this.code = code;
        this.titleUz = titleUz;
        this.titleRu = titleRu;
        this.titleEn = titleEn;
    }

    public HttpStatus status() {
        return status;
    }

    public String code() {
        return code;
    }

    /**
     * Title in the caller's language from an Accept-Language value such as "ru-RU,ru;q=0.9,en".
     * No header means Uzbek (the home market); a language we do not translate gets English.
     */
    public String localizedTitle(String acceptLanguage) {
        if (acceptLanguage == null || acceptLanguage.isBlank()) {
            return titleUz;
        }
        String first = acceptLanguage.split(",")[0].split(";")[0].trim().toLowerCase();
        String lang = first.split("[-_]")[0];
        return switch (lang) {
            case "uz" -> titleUz;
            case "ru" -> titleRu;
            default -> titleEn;
        };
    }}
