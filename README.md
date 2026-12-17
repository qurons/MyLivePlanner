# My Live Planner — Monorepo

TZ asosida qurilgan loyiha tuzilmasi:

- `backend/` — Java 25 LTS + Spring Boot 4.2 + Spring Modulith 2.0 + Spring AI 2.0 + PostgreSQL 18 (`pgvector`) + Flyway
- `mobile/` — Kotlin Multiplatform (`2.4.20`) + Compose Multiplatform (`1.12.2`) + Room 3 + Ktor 3.6 + Koin 4.2 (Android `minSdk 26`, `targetSdk 36`; iOS targetlar)
- `admin/` — Angular 22 + Angular Material 22 + Apache ECharts 6
- `infra/` — Docker Compose (PostgreSQL 18 `pgvector`, Valkey/Redis, MinIO, Prometheus)
- `.github/workflows/ci.yml` — Backend, Mobile va Admin CI pipeline

## Lokal ishga tushirish

### 1. Faqat infratuzilma (dev rejimi)
```bash
docker compose -f infra/docker-compose.yml up -d
```

### 2. Backend
```bash
cd backend
./gradlew test
./gradlew bootRun
```
- Swagger UI (dev): `http://localhost:8080/swagger-ui.html`
- `bootRun` `dev` profilida ishlaydi (faqat lokal, ochiq dev sirlar). Boshqa profilda `DB_PASSWORD`, `JWT_SECRET`, `JOURNAL_ENC_KEY` muhitdan berilishi shart, aks holda backend ishga tushmaydi.
- Birinchi Super Admin `ADMIN_BOOTSTRAP_EMAIL` va `ADMIN_BOOTSTRAP_PASSWORD` (12+ belgi) muhit o'zgaruvchilaridan yaratiladi. Standart parol yo'q.

### 3. Admin panel
```bash
cd admin
npm install
npm start
```
Brauzerda: `http://localhost:4200` (API so'rovlar `proxy.conf.json` orqali `localhost:8080` ga yo'naltiriladi).

### 4. Mobil ilova (KMP / Android)
```bash
cd mobile
./gradlew jvmTest :androidApp:assembleDebug
```
APK: `mobile/androidApp/build/outputs/apk/debug/androidApp-debug.apk`

### 5. To'liq Docker stek
```bash
docker compose -f infra/docker-compose.yml --profile full up --build -d
```
