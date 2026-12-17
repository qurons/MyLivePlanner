# My Live Planner — Texnik topshiriq (TZ)

Nov 23, 2026 · @Kuranboy · Versiya 1.1 (Amalga oshirish o'zgartirishlari kiritilgan)

## 1. Loyiha haqida umumiy ma'lumot

My Live Planner — odamga 10–20 yillik hayot vizyonini yillik, oylik, haftalik va kunlik harakatlarga aylantirishga hamda kundalik daromad va xarajatlarini boshqarishga yordam beradigan, AI murabbiyli mobil ilova.

| Parametr | Qiymat |
| --- | --- |
| Mahsulot nomi | My Live Planner |
| Platformalar | Android (1-bosqich), iOS (2-bosqich), Admin panel (veb) |
| Mobil texnologiya | Kotlin Multiplatform (KMP) + Compose Multiplatform |
| Backend | Java 25 LTS + Spring Boot 4.2, PostgreSQL 18 |
| Admin panel | Angular 22 |
| AI | Spring AI 2.x orqali LLM (asosiy: Anthropic Claude), zaxira provayder bilan |
| Interfeys tillari | O'zbek (lotin), rus, ingliz; o'zbek kirill — keyingi bosqich |
| Valyutalar | UZS (asosiy), USD, RUB, EUR |

### 1.1. Muammo

- Odamlar katta maqsad qo'yadi, lekin uni bugungi aniq qadamga bo'lib chiqmaydi — maqsad orzu bo'lib qoladi.
- Reja, vazifa, odat va pul turli ilovalarda tarqalgan: eslatmalar, kalendar, moliya ilovasi bir-biri bilan bog'lanmagan.
- Pul va maqsad o'rtasida bog'liqlik yo'q: "5 yilda uy olaman" degan maqsad oylik jamg'arma rejasiga aylanmaydi.
- Bozordagi rejalashtiruvchilar o'zbek tilida emas va mahalliy hayot uslubiga (so'm, to'y, oila xarajatlari) moslashmagan.

### 1.2. Yechim

Bitta ilovada beshta qatlam birlashtiriladi:

1. **Hayot xaritasi** — 8 ta hayot sohasi bo'yicha 10–20 yillik vizyon.
2. **Maqsadlar kaskadi** — vizyon → uzoq muddatli → yillik → choraklik → oylik → haftalik → kunlik.
3. **Ijro** — vazifalar, odatlar, kalendar, eslatmalar, haftalik sharh.
4. **Moliya** — hisoblar, daromad/xarajat, byudjet, jamg'arma maqsadlari (hayot maqsadlariga bog'langan), qarzlar.
5. **AI murabbiy** — maqsadni bo'laklarga ajratadi, haftani rejalashtiradi, tabiiy tilda kiritishni tushunadi, progress va xarajatlarni tahlil qiladi.

### 1.3. Maqsadli auditoriya

- 18–45 yosh: talabalar, yosh mutaxassislar, tadbirkorlar, yosh oilalar.
- Hudud: O'zbekiston (asosiy), keyin Markaziy Osiyo va MDH.
- Ehtiyoj: "hayotimni tartibga solmoqchiman", "pulim qayerga ketayotganini bilmoqchiman", "katta maqsadim bor, qayerdan boshlashni bilmayman".

### 1.4. Muvaffaqiyat ko'rsatkichlari (taklif)

| Ko'rsatkich | Maqsad (relizdan 6 oy keyin) |
| --- | --- |
| D30 retention | ≥ 20% |
| Haftalik reja tuzgan WAU ulushi | ≥ 60% |
| Onboardingni tugatganlar | ≥ 70% |
| Free → Premium konversiya | 3–5% |
| AI takliflarini qabul qilish darajasi | ≥ 60% |
| Crash-free sessiyalar | ≥ 99.5% |

## 2. Atamalar va tushunchalar

| Atama | Ta'rif |
| --- | --- |
| Hayot sohasi | Hayotning 8 yo'nalishi: Salomatlik, Oila va munosabatlar, Karyera/Biznes, Moliya, Ta'lim va o'sish, Ma'naviyat, Dam olish va hobbi, Jamiyat. Foydalanuvchi nomini, rangini o'zgartira va yangi qo'sha oladi. |
| Hayot g'ildiragi | Har bir sohani 1–10 ball bilan baholash; chorakda bir marta qayta baholanadi. |
| Vizyon | 10–20 yildan keyingi istalgan hayot tasviri, har bir soha bo'yicha matn va rasm. |
| Uzoq muddatli maqsad | 3–10 yillik maqsad, vizyonga bog'langan. |
| Yillik maqsad | Kalendar yili ichida erishiladigan maqsad. |
| Choraklik kalit natija | Yillik maqsadning 3 oylik o'lchanadigan bo'lagi (OKR uslubida). |
| Oylik / haftalik reja | Davr uchun ustuvorliklar, vazifalar va sharh. |
| Vazifa | Aniq bajariladigan ish: muddat, vaqt, davomiylik, ustuvorlik. |
| Odat | Takrorlanuvchi harakat (har kuni, haftada N marta); ketma-ketlik (streak) hisoblanadi. |
| Milestone | Maqsad ichidagi muhim oraliq nuqta. |
| Check-in | Maqsad o'lchovining qo'lda kiritilgan joriy qiymati. |
| Hisob | Pul saqlanadigan joy: naqd, karta, bank hisobi, elektron hamyon, jamg'arma. |
| Tranzaksiya | Daromad, xarajat yoki hisoblar orasidagi o'tkazma. |
| Byudjet | Kategoriya bo'yicha oylik xarajat limiti. |
| Jamg'arma maqsadi | Summa va muddatli moliyaviy maqsad; hayot maqsadiga bog'lanadi. |
| Haftalik sharh | Hafta oxirida bajarilgan/bajarilmaganlarni tahlil qilib, keyingi haftani rejalash marosimi. |
| AI murabbiy | LLM asosidagi yordamchi: suhbat, reja tuzish, tahlil, tabiiy tilda kiritish. |
| AI taklifi | AI yaratgan qoralama (maqsad, vazifa, tranzaksiya); foydalanuvchi tasdiqlamaguncha saqlanmaydi. |
| Offline-first | Ilova internetsiz ishlaydi; lokal baza asosiy, server bilan keyin sinxronlanadi. |
| Outbox | Serverga hali yuborilmagan lokal o'zgarishlar navbati. |
| MVP | Bozorga chiqariladigan birinchi minimal to'liq versiya. |

## 3. Rejalashtirish metodologiyasi

Ilovaning yadrosi — 7 darajali kaskad: vizyon pastga qarab bo'laklarga ajratiladi (AI yordamida), bajarilgan vazifalar progressi esa yuqoriga avtomatik yig'iladi.

&#91;embedded content: Rejalashtirish kaskadi · 7 daraja\]

Ko'k strelka — AI rejalash yo'nalishi, yashil — progress yig'ilishi; o'ngdagi so'zlar har bir daraja qachon qayta ko'rib chiqilishini bildiradi.

### 3.1. Asos qilingan metodlar

- **Hayot g'ildiragi (Wheel of Life)** — 8 soha muvozanatini baholash va kuzatish.
- **SMART** — maqsad aniq, o'lchanadigan, erishiladigan, dolzarb va muddatli bo'lishi.
- **OKR** — choraklik kalit natijalar orqali yillik maqsadni o'lchash.
- **Eisenhower matritsasi** — vazifalarni muhim/shoshilinch bo'yicha saralash.
- **Haftalik sharh (GTD Weekly Review)** — har hafta rejani yangilash marosimi.
- **Odat ketma-ketligi (streak)** — katta maqsadni kichik kundalik harakatlarga bog'lash.

### 3.2. Misol: bitta maqsadning kaskadi

| Daraja | Misol |
| --- | --- |
| Vizyon (2046) | O'z stomatologiya klinikam bor, 20 xodim, oilam bilan Toshkentda yashayman |
| Uzoq muddatli (2031) | Stomatolog diplomi va 2 yillik amaliyot |
| Yillik (2027) | Tibbiyot institutiga kirish |
| Choraklik (2027-Q1) | Biologiya testlarida natijani 60% dan 85% ga chiqarish |
| Oylik (yanvar) | 4 ta bobni tugatish, 8 ta sinov testi |
| Haftalik | Dushanba–juma har kuni 1 soat biologiya, shanba — sinov testi |
| Kunlik | 19:00–20:00 — "Hujayra" bobi konspekti |
| Moliya | "Klinika kapitali" jamg'armasi: 500 mln so'm, 20 yilda — oyiga ≈2,1 mln so'm |

### 3.3. Kitoblardan olingan metodlar

Ilova metodologiyasi uchta kitobga tayanadi: "Designing Your Life" — nima qilishni topish, "7 Habits" — nimani birinchi qilishni tanlash, "Atomic Habits" — har kuni bajarib borish. Quyida har kitobning asosiy g'oyalari o'z so'zlarimiz bilan qisqacha berilgan va ilovadagi funksiyasi (FR-BOOK ID'lari 5.13-bo'limda) ko'rsatilgan.

#### "Designing Your Life" — Bill Burnett, Dave Evans (2016)

Asosiy g'oya: hayotni dizayn loyihasi kabi qurish — yagona "to'g'ri" rejani izlamasdan, bir nechta variant yaratish va ularni kichik, arzon tajribalar bilan sinab ko'rish.

| G'oya | Mazmuni (qisqacha) | Ilovadagi funksiya |
| --- | --- | --- |
| Hayot paneli (Dashboard) | Hayot 4 ko'rsatkichda: Salomatlik, Ish, O'yin (zavq), Sevgi; har biri bo'shdan to'lagacha shkala | Onboardingda 4 shkalali tezkor baholash; har hafta yangilanadi (FR-BOOK-01) |
| Ish qarashi va Hayot qarashi | Ish nima uchun kerakligi va hayot mazmuni haqida ikki qisqa yozma fikr; ularning bir-biriga mosligi | Vizyon modulida ikki matn (taxminan 250 so'zdan), AI mosligini tahlil qiladi (FR-BOOK-02) |
| "Yaxshi vaqt" kundaligi | Kundalik ishlarda qiziqish va energiyani qayd etish; AEIOU (faoliyat, muhit, muloqot, narsalar, odamlar) bilan tahlil | Vazifa bajarilgach energiya (+/−) va qiziqish (1–5) belgisi; haftalik AI xulosasi (FR-BOOK-03) |
| Odisseya rejalari | Keyingi 5 yil uchun 3 ta muqobil reja: hozirgi yo'l; u yo'l yopilsa; pul va boshqalar fikri muhim bo'lmasa. Har biri resurs, yoqimlilik, ishonch, uyg'unlik bo'yicha baholanadi | "3 ta hayot varianti" ekrani; tanlangan variant uzoq muddatli maqsadlarga aylanadi (FR-BOOK-04) |
| Prototiplash | Katta qarordan oldin arzon sinov: o'sha yo'ldagi odam bilan suhbat yoki qisqa tajriba | "Tajriba" turidagi vazifa: savol, kim/nima, natija, xulosa (FR-BOOK-05) |
| Gravitatsiya muammolari | O'zgartirib bo'lmaydigan holat bilan kurashmasdan, uni qabul qilib, hal qilsa bo'ladigan savolga o'tish | AI murabbiy to'siqni "o'zgartirsa bo'ladi / bo'lmaydi" deb ajratib, savolni qayta shakllantiradi (AI-15) |
| Yaxshi tanlash | Variantlarni ko'paytirish → toraytirish → tanlash → afsuslanmasdan oldinga yurish | "Qaror" vositasi: variantlar, mezonlar, tanlov va uning sababi saqlanadi (FR-BOOK-06) |
| Xatoni qayta shakllantirish | Xatolarni tasodifiy xato, doimiy zaiflik va o'sish imkoniyatiga ajratib, saboq olish | Haftalik sharhda "xatolar va saboqlar" bloki (FR-BOOK-07) |
| Jamoa va murabbiylar | Yo'lni yolg'iz emas, maslahatchi va hamfikrlar bilan o'tish | "Mening jamoam": hamroh qo'shish, progressni ulashish (v2) |

#### "Atomic Habits" — James Clear (2018)

Asosiy g'oya: katta natija kichik, har kuni takrorlanadigan odatlar yig'indisidan keladi; maqsaddan ko'ra tizim va "qanday odam bo'lmoqchiman" degan shaxsiyat muhimroq.

| G'oya | Mazmuni (qisqacha) | Ilovadagi funksiya |
| --- | --- | --- |
| Shaxsiyatga asoslangan odat | Har bir harakat — kim bo'lmoqchi ekanligingiz uchun berilgan "ovoz" | Odat yaratishda "Men … odamman" jumlasi; har check-in shu shaxsiyatga "ovoz" sifatida sanaladi (FR-BOOK-08) |
| Odat halqasi va 4 qonun | Signal → istak → harakat → mukofot; yaxshi odatni ko'rinadigan, jozibali, oson va qoniqarli qilish | Odat ustasi 4 qadamda: signal, jozibadorlik, minimal versiya, mukofot (FR-BOOK-09) |
| Amalga oshirish niyati | "Men \[harakat\]ni \[vaqt\]da \[joy\]da qilaman" | Odat formasida vaqt + joy maydonlari; eslatma shu jumla bilan keladi (FR-BOOK-09) |
| Odatni zanjirlash | "\[Mavjud odat\]dan keyin \[yangi odat\]" | Odatni boshqa odatdan keyin bog'lash, ertalabki/kechki zanjirlar (FR-BOOK-10) |
| 2 daqiqa qoidasi | Yangi odatni 2 daqiqalik boshlang'ich versiyaga qisqartirish | Har odatda "minimal versiya"; og'ir kunda shuni bajarish streakni saqlaydi (FR-BOOK-09) |
| Ikki marta o'tkazmaslik | Bir marta o'tkazish — tasodif, ketma-ket ikki marta — yangi (yomon) odatning boshlanishi | Bir kun o'tkazilsa ertasi kuni maxsus eslatma va minimal versiya taklifi (FR-BOOK-11) |
| Odatlar hisob varag'i | Hozirgi kundalik odatlarni yozib, foydali (+), zararli (−), neytral (=) deb belgilash | "Odatlar auditi" ekrani (FR-BOOK-12) |
| Muhit dizayni | Yaxshi odat signalini ko'rinadigan, yomon odatnikini ko'rinmas qilish | Odat yaratishda AI muhit bo'yicha 2–3 aniq maslahat beradi (AI-16) |
| Yomon odatni tashlash | 4 qonunning teskarisi: ko'rinmas, jozibasiz, qiyin, qoniqarsiz qilish | "Tashlanadigan odat" turi: toza kunlar soni, qaytalanishlar, triggerlar (FR-BOOK-13) |
| 1% yaxshilanish | Kichik o'sish murakkab foiz kabi yig'iladi (1,01^365 ≈ 37,8); natija kech ko'rinadi | Statistikada "1% egri chizig'i" va natija ko'rinmagan davr uchun izoh (FR-STAT) |
| Javobgarlik hamkori | Boshqa odam oldida majburiyat olish | Hamroh bilan streak ulashish va qisqa "odat shartnomasi" (v1.1) |

#### "The 7 Habits of Highly Effective People" — Stephen R. Covey (1989)

Asosiy g'oya: samaradorlik qadriyat va tamoyillardan boshlanadi — avval shaxsiy g'alaba (1–3-odatlar), keyin odamlar bilan g'alaba (4–6), va doimiy yangilanish (7).

| Odat | Mazmuni (qisqacha) | Ilovadagi funksiya |
| --- | --- | --- |
| 1. Proaktiv bo'lish | Ta'sir doirasi (qila olaman) va tashvish doirasini (ta'sir qila olmayman) ajratish; javobni o'zi tanlash | Sharhda muammolar ikki doiraga ajratiladi; AI faqat ta'sir doirasidagi qadamni taklif qiladi (FR-BOOK-14) |
| 2. Oxirini ko'zlab boshlash | Shaxsiy missiya bayonoti; umr oxirida yaqinlar siz haqingizda nima deyishini tasavvur qilish | Onboardingda "80 yoshdagi tavalludim" mashqi va AI bilan missiya bayonoti; missiya vizyon tepasida turadi (FR-BOOK-15) |
| 3. Muhimini birinchi qilish | 4 kvadrantli vaqt matritsasi, asosiy e'tibor II kvadrantga (muhim, lekin shoshilinch emas); haftani rollar va "katta toshlar" bo'yicha rejalash | Haftalik reja: rollar → har rolga 1–2 katta tosh → avval toshlar kalendarga; II kvadrant ulushi statistikasi (FR-BOOK-16) |
| 4. G'alaba–g'alaba | Ikki tomonga ham foydali yechim izlash | Munosabat maqsadlari uchun AI suhbat tayyorgarligi (v2) |
| 5. Avval tushunish | Avval tinglab tushunish, keyin o'z fikrini aytish | "Muhim suhbatga tayyorgarlik" AI ssenariysi (v2) |
| 6. Sinergiya | Farqlardan yangi, kuchliroq yechim chiqarish | Oila rejimi: umumiy maqsad va byudjet (v2) |
| 7. Arrani charxlash | 4 yo'nalishda muntazam yangilanish: jismoniy, aqliy, ijtimoiy-hissiy, ma'naviy | Haftalik "yangilanish" check-in'i, hayot sohalariga bog'langan (FR-BOOK-17) |
| Rollar | Hayotdagi rollar (ota, rahbar, talaba …) orasida muvozanat | Profilda rollar; maqsad va vazifalarga rol tegi (FR-BOOK-18) |

### 3.4. Uch kitob ilovada qanday birlashadi

1. **Aniqlash** (Designing Your Life + Covey 2-odat) — hayot paneli, ish va hayot qarashi, missiya, "80 yosh" mashqi → vizyon.
2. **Variantlar** (Designing Your Life) — 3 ta Odisseya rejasi → prototip-tajribalar → bittasini tanlash.
3. **Rejalash** (Covey 3-odat) — tanlangan variant → maqsadlar kaskadi → rollar bo'yicha haftalik katta toshlar.
4. **Ijro** (Atomic Habits) — har maqsad shaxsiyat jumlasi va odatlarga aylanadi: 4 qonun, minimal versiya, zanjirlash.
5. **Yangilanish** (Covey 7-odat + Designing Your Life) — haftalik sharh: energiya kundaligi, xatolar saboqlari, ta'sir doirasi, 4 yo'nalishli yangilanish.

## 4. Foydalanuvchi rollari

Tizimda 3 ta mobil va 5 ta admin roli bor; adminlar foydalanuvchining shaxsiy kontentini (maqsad matni, kundalik, tranzaksiyalar) ko'rmaydi — faqat meta-ma'lumot va agregatlarni ko'radi.

| Rol | Kim | Asosiy imkoniyatlar |
| --- | --- | --- |
| Mehmon | Ro'yxatdan o'tmagan foydalanuvchi | Ilovani lokal rejimda sinash; ma'lumot faqat qurilmada; AI — 3 ta demo so'rov; keyin akkauntga bog'lash |
| Free | Ro'yxatdan o'tgan | Barcha asosiy modullar limitlar bilan (16-bo'lim), sinxron, AI — kunlik limit |
| Premium | Obunachi | Limitsiz modullar, kengaytirilgan AI, hisobot eksporti, vidjetlar |
| Support operator | Qo'llab-quvvatlash xodimi | Murojaatlar, foydalanuvchi meta-ma'lumoti (ro'yxat sanasi, tarif, qurilmalar), sessiyani yakunlash |
| Kontent menejeri | Marketing/kontent | Maqsad shablonlari, kategoriyalar, iqtiboslar, onboarding savollari, push kampaniyalar |
| Billing menejeri | Moliya bo'limi | Tariflar, promo-kodlar, to'lovlar, qaytarishlar |
| Admin | Mahsulot egasi | Yuqoridagi hammasi + AI sozlamalari, feature flag'lar, ilova versiyalari |
| Super admin | Texnik rahbar | Admin + rollar va ruxsatlar, API kalitlari, tizim sozlamalari |

Ruxsatlar RBAC asosida: har bir admin amali alohida permission (masalan `users.block`, `ai.prompts.edit`), rollar permission to'plami. Har bir admin amali audit logga yoziladi.

## 5. Mobil ilova funksional talablari

Mobil ilova 13 ta moduldan iborat; har bir talabda ID va bosqich bor (MVP, v1.1, v2), shu ID'lar test va qabul qilishda ishlatiladi.

### 5.1. Autentifikatsiya va onboarding

| ID | Talab | Bosqich |
| --- | --- | --- |
| FR-AUTH-01 | Telefon raqami + SMS OTP orqali kirish (Eskiz yoki Play Mobile SMS shlyuzi) | MVP |
| FR-AUTH-02 | Google bilan kirish (Android Credential Manager) | MVP |
| FR-AUTH-03 | Apple bilan kirish | iOS |
| FR-AUTH-04 | Mehmon rejimi; keyin akkauntga bog'lab, lokal ma'lumotni serverga ko'chirish | MVP |
| FR-AUTH-05 | Ilovaga kirishda PIN yoki biometrik qulf (ixtiyoriy) | MVP |
| FR-AUTH-06 | Email + parol (zaxira usul), faol sessiyalar ro'yxati | v1.1 |
| FR-ONB-01 | Til tanlash, ism, tug'ilgan yil (hayot vaqt chizig'i uchun), vaqt zonasi | MVP |
| FR-ONB-02 | Hayot g'ildiragi: 8 soha bo'yicha 1–10 baholash | MVP |
| FR-ONB-03 | Eng muhim 3 ta sohani tanlash | MVP |
| FR-ONB-04 | AI bilan vizyon suhbati (5–7 savol) → vizyon qoralamasi | MVP |
| FR-ONB-05 | Birinchi maqsad va birinchi haftalik reja (AI taklifi), maqsad: 5 daqiqada tayyor reja | MVP |
| FR-ONB-06 | Moliya boshlanishi: asosiy valyuta, 1–2 hisob, oylik daromad (ixtiyoriy) | MVP |

### 5.2. "Bugun" ekrani (bosh sahifa)

| ID | Talab | Bosqich |
| --- | --- | --- |
| FR-TODAY-01 | Kun fokusi: eng muhim 3 ta vazifa (MIT) | MVP |
| FR-TODAY-02 | Bugungi vazifalar vaqt bloklari bilan; bir bosishda bajarildi deb belgilash | MVP |
| FR-TODAY-03 | Bugungi odatlar check-in'i (bosish yoki son kiritish) | MVP |
| FR-TODAY-04 | Faol maqsadlar progressi (gorizontal kartalar) | MVP |
| FR-TODAY-05 | Moliya kartasi: bugungi xarajat, oylik byudjet qoldig'i, bugun yana qancha sarflash mumkinligi | MVP |
| FR-TODAY-06 | AI kunlik maslahati (1 ta karta) | MVP |
| FR-TODAY-07 | Tezkor qo'shish (FAB): vazifa, odat, xarajat, daromad, qayd; matn yoki ovoz | MVP (ovoz — v1.1) |
| FR-TODAY-08 | Kun yakuni refleksiyasi: 3 savol + kayfiyat (1–5) | v1.1 |

### 5.3. Hayot xaritasi va vizyon

| ID | Talab | Bosqich |
| --- | --- | --- |
| FR-VIS-01 | 8 soha bo'yicha vizyon bayonoti (matn) va gorizont yili (masalan, 2046) | MVP |
| FR-VIS-02 | Vizyon taxtasi: har soha uchun rasmlar (galereya yoki kamera) | MVP |
| FR-VIS-03 | Hayot vaqt chizig'i: hozirgi yoshdan +20 yilgacha, har yilga bog'langan maqsadlar | MVP |
| FR-VIS-04 | Hayot g'ildiragi diagrammasi va choraklik qayta baholash tarixi | MVP |
| FR-VIS-05 | Vizyonni rasm/PDF sifatida eksport qilish va ulashish | v1.1 |

### 5.4. Maqsadlar

| ID | Talab | Bosqich |
| --- | --- | --- |
| FR-GOAL-01 | Ierarxiya: vizyon → uzoq muddatli → yillik → choraklik → oylik → haftalik → vazifa; har bir maqsad ota-maqsadga bog'lanadi | MVP |
| FR-GOAL-02 | SMART maydonlari: nom, tavsif, soha, o'lchov turi (son, foiz, ha/yo'q, summa), boshlang'ich va maqsad qiymat, birlik, boshlanish/tugash sanasi, "nima uchun", ustuvorlik | MVP |
| FR-GOAL-03 | Progress avtomatik: bola maqsadlar va vazifalardan vaznli o'rtacha yoki o'lchov qiymatidan | MVP |
| FR-GOAL-04 | Milestone'lar va check-in (qiymat + izoh) | MVP |
| FR-GOAL-05 | Holatlar: Qoralama, Faol, Pauza, Bajarildi, Bekor qilindi, Arxiv | MVP |
| FR-GOAL-06 | Daraxt ko'rinishi va ro'yxat ko'rinishi; soha va holat bo'yicha filtr | MVP |
| FR-GOAL-07 | Moliyaviy maqsadga bog'lash (masalan, "Uy olish" → jamg'arma maqsadi) | MVP |
| FR-GOAL-08 | Maqsad shablonlari kutubxonasi (IELTS 7.0, 10 km yugurish, 100 mln so'm jamg'arma va h.k.), admin boshqaradi | v1.1 |
| FR-GOAL-09 | AI dekompozitsiya va SMART tekshiruv (6-bo'lim) | MVP |

### 5.5. Rejalashtirish (yil / chorak / oy / hafta / kun)

| ID | Talab | Bosqich |
| --- | --- | --- |
| FR-PLAN-01 | Yil ko'rinishi: 12 oy kartasi, har oyda maqsadlar va asosiy sanalar | MVP |
| FR-PLAN-02 | Chorak ko'rinishi: kalit natijalar va progress | MVP |
| FR-PLAN-03 | Oy ko'rinishi: kalendar to'ri, kun bandligi indikatori | MVP |
| FR-PLAN-04 | Hafta ko'rinishi: 7 ustun, vaqt bloklari, haftaning 3 ustuvorligi | MVP |
| FR-PLAN-05 | Kun ko'rinishi: soatlik timeline | MVP |
| FR-PLAN-06 | Vazifani kunlar va vaqtlar orasida sudrab ko'chirish (drag & drop) | MVP |
| FR-PLAN-07 | Haftalik rejalash marosimi: o'tgan hafta sharhi → 3 ustuvorlik → vazifalarni kunlarga taqsimlash (AI yordamida) | MVP |
| FR-PLAN-08 | Oylik va yillik sharh shablonlari | v1.1 |
| FR-PLAN-09 | Qurilma kalendari bilan ikki tomonlama sinxron (Android CalendarProvider) | v1.1 |
| FR-PLAN-10 | Haftaning birinchi kuni sozlanadi (standart — dushanba) | MVP |

### 5.6. Vazifalar va odatlar

| ID | Talab | Bosqich |
| --- | --- | --- |
| FR-TASK-01 | Vazifa: nom, izoh, sana, vaqt, davomiylik, ustuvorlik, Eisenhower kvadranti, teglar, maqsadga bog'lash | MVP |
| FR-TASK-02 | Kichik vazifalar (checklist) va rasm ilova qilish | MVP |
| FR-TASK-03 | Takrorlanish (RFC 5545 RRULE: har kuni, ish kunlari, har oyning 1-sanasi va h.k.) | MVP |
| FR-TASK-04 | Eslatmalar (lokal bildirishnoma, bir nechta eslatma) | MVP |
| FR-TASK-05 | Bajarilmagan vazifalarni ertangi kunga ko'chirish taklifi | MVP |
| FR-HAB-01 | Odat: chastota (har kuni, haftada N marta, tanlangan kunlar), maqsad son va birlik (masalan 8 stakan) | MVP |
| FR-HAB-02 | Streak (joriy/eng yaxshi), kalendar issiqlik xaritasi | MVP |
| FR-HAB-03 | Streak muzlatish (oyiga 2 kun) | v1.1 (Premium) |
| FR-HAB-04 | Fokus taymer (Pomodoro 25/5) vazifaga bog'langan | v1.1 |

### 5.7. Moliya

| ID | Talab | Bosqich |
| --- | --- | --- |
| FR-FIN-01 | Hisoblar: naqd, karta, bank hisobi, elektron hamyon, jamg'arma; karta raqami saqlanmaydi (faqat nom va ixtiyoriy oxirgi 4 raqam) | MVP |
| FR-FIN-02 | Tranzaksiya: tur (daromad/xarajat/o'tkazma), summa, valyuta, kategoriya, sana-vaqt, hisob, izoh, teg, chek rasmi, maqsadga bog'lash | MVP |
| FR-FIN-03 | Tezkor kiritish: xarajat 3 bosishda; tabiiy tilda ("tushlik 45 ming") — AI | MVP |
| FR-FIN-04 | Kategoriyalar: tayyor ro'yxat (Oziq-ovqat, Transport, Uy-joy, Kommunal, Aloqa, Salomatlik, Ta'lim, Kiyim, Ko'ngilochar, Sovg'alar va to'ylar, Oila, Biznes, Boshqa) + o'z kategoriyalari | MVP |
| FR-FIN-05 | Byudjet: kategoriya bo'yicha oylik limit, 80% va 100% da ogohlantirish, kunlik ruxsat etilgan qoldiq | MVP |
| FR-FIN-06 | Kunlik daromad/xarajat yakuni va kunlik balans grafigi | MVP |
| FR-FIN-07 | Jamg'arma maqsadlari: summa, muddat, kerakli oylik summa avtomatik, hayot maqsadiga bog'lanadi | MVP |
| FR-FIN-08 | Takrorlanuvchi to'lovlar (ijara, kommunal, obunalar) va eslatma | v1.1 |
| FR-FIN-09 | Qarzlar: berilgan/olingan, muddat, qisman qaytarish | v1.1 |
| FR-FIN-10 | Ko'p valyuta: kurslar Markaziy bank (cbu.uz) ochiq ma'lumotlaridan kuniga 1 marta; hisobotlar asosiy valyutada | MVP |
| FR-FIN-11 | Hisobotlar: daromad va xarajat (oylar bo'yicha), kategoriya ulushlari, jamg'arma darajasi (%) | MVP |
| FR-FIN-12 | CSV/XLSX eksport va CSV import | v1.1 |
| FR-FIN-13 | Chek rasmini AI bilan o'qish (summa, sana, kategoriya) | v2 |

Bank SMS'larini avtomatik o'qish rejalashtirilmaydi: Google Play SMS ruxsatlarini qattiq cheklaydi; o'rniga chek skaneri va CSV import beriladi.

### 5.8. Statistika

| ID | Talab | Bosqich |
| --- | --- | --- |
| FR-STAT-01 | Vazifalarni bajarish foizi, odat izchilligi, maqsadlar progressi (hafta/oy/yil) | MVP |
| FR-STAT-02 | Hayot g'ildiragi dinamikasi (choraklar bo'yicha) | MVP |
| FR-STAT-03 | "Yil yakuni" ulashiladigan hisobot | v1.1 |

### 5.9. Kundalik va refleksiya

| ID | Talab | Bosqich |
| --- | --- | --- |
| FR-JRN-01 | Kunlik qayd (matn), 3 ta shukronalik, kayfiyat | v1.1 |
| FR-JRN-02 | Haftalik sharh shabloni (nima yaxshi bo'ldi, nima to'sqinlik qildi, nimani o'zgartiraman) | MVP |
| FR-JRN-03 | Kundalik matni serverda ilova darajasida shifrlanadi | v1.1 |

### 5.10. Bildirishnomalar

| ID | Talab | Bosqich |
| --- | --- | --- |
| FR-NOT-01 | Vazifa va odat eslatmalari (lokal, internetsiz ishlaydi) | MVP |
| FR-NOT-02 | Ertalabki reja (07:30) va kun yakuni (21:30) — vaqtni foydalanuvchi o'zgartiradi | MVP |
| FR-NOT-03 | Haftalik rejalash marosimi eslatmasi (yakshanba kechqurun) | MVP |
| FR-NOT-04 | Byudjet ogohlantirishi, streak xavf ostida | MVP |
| FR-NOT-05 | AI proaktiv xabarlar (maqsad orqada qolmoqda va h.k.) | v1.1 (Premium) |
| FR-NOT-06 | Jimlik soatlari va kategoriya bo'yicha o'chirish | MVP |

### 5.11. Sozlamalar va hisob

| ID | Talab | Bosqich |
| --- | --- | --- |
| FR-SET-01 | Profil, til, mavzu (yorug'/qorong'i/tizim), asosiy valyuta, hafta boshi | MVP |
| FR-SET-02 | AI sozlamalari: murabbiy uslubi (yumshoq/qat'iy), AI'ga moliyaviy ma'lumotni berishga rozilik (opt-in) | MVP |
| FR-SET-03 | Ma'lumotlarni eksport (JSON/CSV) | v1.1 |
| FR-SET-04 | Akkauntni o'chirish ilova ichida va veb sahifada (Google Play talabi); 30 kun ichida qaytarish | MVP |
| FR-SET-05 | Premium obuna boshqaruvi | MVP |

### 5.12. Offline va vidjetlar

| ID | Talab | Bosqich |
| --- | --- | --- |
| FR-OFF-01 | Barcha CRUD amallar internetsiz ishlaydi; AI va sinxron internet talab qiladi | MVP |
| FR-OFF-02 | Sinxron holati indikatori (sinxronlandi / kutilmoqda / xato) | MVP |
| FR-WID-01 | Android vidjetlari (Jetpack Glance): bugungi vazifalar, tezkor xarajat | v1.1 |

### 5.13. Kitob metodlariga asoslangan funksiyalar

Bu funksiyalar 3.3-bo'limdagi metodlarni ilovaga aylantiradi; 18 ta talabdan 11 tasi MVP'ga kiradi.

| ID | Talab | Manba | Bosqich |
| --- | --- | --- | --- |
| FR-BOOK-01 | Hayot paneli: Salomatlik, Ish, O'yin, Sevgi — 4 ta shkala; onboardingda va har yakshanba yangilanadi, tarix grafigi | Designing Your Life | MVP |
| FR-BOOK-02 | "Ish qarashi" va "Hayot qarashi" matnlari (≈250 so'zdan); AI ular orasidagi moslikni va ziddiyatlarni ko'rsatadi | Designing Your Life | MVP |
| FR-BOOK-03 | Vazifa bajarilgach energiya (+/−) va qiziqish (1–5) belgisi; haftalik "nima energiya beradi / oladi" xulosasi (AEIOU) | Designing Your Life | v1.1 |
| FR-BOOK-04 | Odisseya rejalari: 5 yillik 3 ta variant (nomi, asosiy voqealar yillar bo'yicha, 3 ta savol); har biri resurs, yoqimlilik, ishonch, uyg'unlik shkalasida; bittasini tanlab uzoq muddatli maqsadlarga aylantirish | Designing Your Life | MVP |
| FR-BOOK-05 | "Tajriba" vazifa turi: savol, usul (suhbat / sinov), kim yoki qayerda, natija va xulosa; Odisseya variantiga bog'lanadi | Designing Your Life | v1.1 |
| FR-BOOK-06 | "Qaror" vositasi: variantlar, mezonlar va vaznlar, tanlangan variant va sababi; 3 oydan keyin "qaror qanday bo'ldi?" eslatmasi | Designing Your Life | v1.1 |
| FR-BOOK-07 | Haftalik sharhda "xatolar va saboqlar": xato turi (tasodifiy, doimiy zaiflik, o'sish imkoniyati) va saboq | Designing Your Life | MVP |
| FR-BOOK-08 | Odatga shaxsiyat jumlasi ("Men har kuni o'qiydigan odamman"); shaxsiyat bo'yicha "ovozlar" soni ko'rsatiladi | Atomic Habits | MVP |
| FR-BOOK-09 | Odat yaratish ustasi: signal (vaqt + joy, "Men ... da ... da qilaman" jumlasi), jozibadorlik (yoqimli ish bilan juftlash), minimal 2 daqiqalik versiya, mukofot | Atomic Habits | MVP |
| FR-BOOK-10 | Odatni zanjirlash: "... dan keyin" bog'lanish; ertalabki va kechki zanjirlar bitta kartada | Atomic Habits | MVP |
| FR-BOOK-11 | "Ikki marta o'tkazmaslik": 1 kun o'tkazilsa ertasi kuni maxsus eslatma va faqat minimal versiyani bajarish taklifi | Atomic Habits | MVP |
| FR-BOOK-12 | Odatlar auditi: kundalik odatlarni yozib, +/−/= deb belgilash; zararli odatlar uchun "tashlash" taklifi | Atomic Habits | v1.1 |
| FR-BOOK-13 | "Tashlanadigan odat" turi: toza kunlar hisoblagichi, qaytalanishlar va triggerlar jurnali, to'siq (qiyinlashtirish) rejasi | Atomic Habits | v1.1 |
| FR-BOOK-14 | Haftalik sharhda muammolarni "ta'sir doiram / tashvish doiram" bo'yicha ajratish; ta'sir doirasidagi biror qadam vazifaga aylanadi | 7 Habits (1) | v1.1 |
| FR-BOOK-15 | Missiya bayonoti: "80 yoshdagi tavalludim" mashqi (oila, do'st, hamkasb nima deydi) → AI bilan 3–5 jumlali missiya; vizyon ekranining tepasida turadi | 7 Habits (2) | MVP |
| FR-BOOK-16 | Haftalik reja rollar bo'yicha: har rolga 1–2 "katta tosh" → avval ular kalendarga joylanadi; statistikada II kvadrant (muhim, shoshilinch emas) vaqti ulushi | 7 Habits (3) | MVP |
| FR-BOOK-17 | "Arrani charxlash" haftalik check-in: jismoniy, aqliy, ijtimoiy-hissiy, ma'naviy — har biriga kamida 1 ta harakat | 7 Habits (7) | v1.1 |
| FR-BOOK-18 | Rollar: profilda 3–7 ta rol (ota, rahbar, talaba …); maqsad, vazifa va odatlarga rol tegi; rollar bo'yicha vaqt taqsimoti | 7 Habits | MVP |

**Yangilangan onboarding tartibi (7 daqiqadan oshmasligi kerak):** til → hayot paneli (FR-BOOK-01) → rollar (FR-BOOK-18) → "80 yosh" mashqi va missiya (FR-BOOK-15) → birinchi maqsad + uning odati shaxsiyat jumlasi bilan (FR-BOOK-08/09) → haftalik katta toshlar (FR-BOOK-16). Hayot g'ildiragi (8 soha), Odisseya rejalari va ish/hayot qarashi onboardingdan keyin "Vizyon" bo'limida taklif qilinadi, chunki ular 15–30 daqiqa vaqt oladi.

## 6. AI moduli

AI — shaxsiy murabbiy: katta maqsadni bosqichma-bosqich rejaga aylantiradi, haftani tuzadi, tabiiy tildagi gapni yozuvga aylantiradi va moliyani tahlil qiladi; AI yaratgan har bir narsa foydalanuvchi tasdiqlamaguncha "taklif" bo'lib qoladi.

### 6.1. AI imkoniyatlari

| ID | Funksiya | Nima qiladi | Model darajasi | Bosqich |
| --- | --- | --- | --- | --- |
| AI-01 | AI murabbiy (chat) | Maqsadlar, reja va progressni bilgan holda suhbat; tool calling orqali amal bajaradi (vazifa qo'shish, reja ko'chirish) | Kuchli | MVP |
| AI-02 | Vizyon ustasi | Onboardingdagi 5–7 savol javobidan 8 soha bo'yicha vizyon qoralamasi | Kuchli | MVP |
| AI-03 | Maqsad dekompozitsiyasi | "20 yildan keyin o'z klinikam bo'lsin" → uzoq muddatli → yillik → choraklik → oylik maqsadlar + birinchi hafta vazifalari (JSON) | Kuchli | MVP |
| AI-04 | SMART tekshiruvchi | Maqsadni aniqlik, o'lchov, reallik, muddat bo'yicha baholab, tuzatilgan variant beradi | Yengil | MVP |
| AI-05 | Haftalik reja generatori | Ustuvorliklar, muddatlar, bandlik va odatlardan kelib chiqib vazifalarni kunlarga va vaqtlarga taqsimlaydi | Kuchli | MVP |
| AI-06 | Tabiiy til parseri | "Ertaga 9 da Anvar bilan uchrashuv", "taksi 25 ming", "har kuni 20 bet kitob" → vazifa / tranzaksiya / odat qoralamasi | Yengil | MVP |
| AI-07 | Kunlik maslahat | Bugungi reja va progressga mos 1 ta qisqa maslahat | Yengil | MVP |
| AI-08 | Haftalik / oylik sharh | Nima bajarildi, nima to'xtadi, ehtimoliy sabablar, keyingi davr uchun 3 tavsiya | Kuchli | v1.1 |
| AI-09 | Moliyaviy tahlilchi | Xarajat naqshlari, byudjet taklifi, jamg'arma rejasi; investitsiya maslahati bermaydi | Kuchli | v1.1 |
| AI-10 | Ovozli kiritish | O'zbek/rus nutqini matnga (STT) → AI-06 | STT + Yengil | v1.1 |
| AI-11 | Proaktiv xabarlar | Streak xavfda, maqsad orqada, byudjet oshmoqda → shaxsiy, qisqa xabar | Yengil | v1.1 |
| AI-12 | Chek skaneri | Chek rasmidan summa, sana, do'kon, kategoriya (vision) | Kuchli | v2 |

Model darajalari: **yengil** — Claude Haiku 5.5 (`claude-haiku-5-5`), **kuchli** — Claude Sonnet 5.5 (`claude-sonnet-5-5`). Modellar admin paneldan almashtiriladi; zaxira provayder (OpenAI yoki Google Gemini) asosiy provayder ishlamasa avtomatik ulanadi. Yakuniy model tanlovi 0-bosqichdagi o'zbek tili sifati testidan keyin qilinadi.

### 6.2. Ishlash tamoyillari

- **Tasdiqlash oqimi:** AI yaratgan maqsad, vazifa, tranzaksiya `ai_suggestions` jadvaliga "PENDING" holatda yoziladi; ilovada "Qabul qilish / Tahrirlash / Rad etish" tugmalari bilan ko'rsatiladi.
- **Minimal kontekst:** modelga faqat kerakli ma'lumot boradi — profil xulosasi, faol maqsadlar, joriy hafta. Moliyaviy ma'lumot faqat foydalanuvchi rozilik bersa (FR-SET-02).
- **PII maskalash:** telefon, email, karta raqamlari, odam ismlari modelga yuborishdan oldin tokenlarga almashtiriladi va javobda qayta tiklanadi.
- **Til:** javob foydalanuvchi interfeysi tilida (uz/ru/en); o'zbekcha atamalar lug'ati system promptda beriladi.
- **Chegaralar:** tibbiy yoki psixologik tashxis qo'ymaydi; aniq aksiya, kripto yoki kredit tavsiya qilmaydi va moliyaviy javoblarda ogohlantirish matni bor; og'ir ruhiy holat belgilari sezilsa — mutaxassis va ishonch telefoniga yo'naltiradi.
- **Prompt injection himoyasi:** foydalanuvchi matni system promptga qo'shilmaydi; tool argumentlari serverda validatsiya qilinadi; tool'lar faqat JWT'dagi `userId` ma'lumotlari bilan ishlaydi, boshqa foydalanuvchiga kira olmaydi.

### 6.3. Backend'da amalga oshirish (Spring AI)

- **Freymvork:** Spring AI 2.0.x (barqaror), 2.1 GA chiqqach yangilash. Asosiy API — `ChatClient`.
- **Tool calling:** Spring AI 2.0'da `ToolCallingAdvisor` avtomatik ulanadi va to'liq tool chaqiruv aylanishini bajaradi. Tool'lar: `getUserContext`, `listGoals`, `createGoalDraft`, `createTaskDrafts`, `scheduleWeek`, `addTransactionDraft`, `getFinanceSummary`, `getHabitStats`, `searchNotes`.
- **Strukturali javob:** dekompozitsiya, reja va parser natijalari JSON Schema bilan; `StructuredOutputValidationAdvisor` sxemaga mos kelmagan javobni o'zi qayta so'raydi.
- **Xotira:** suhbat tarixi PostgreSQL'da (Chat Memory, JDBC); har suhbatga aniq `conversationId`.
- **RAG:** pgvector'da foydalanuvchining o'z qaydlari va maqsadlari embeddinglari (faqat o'sha foydalanuvchi doirasida qidiriladi) + metodologiya maqolalari bilim bazasi.
- **Streaming:** chat javoblari SSE (`text/event-stream`) orqali; mobil tomonda Ktor SSE klienti.
- **Promptlar:** `ai_prompts` jadvalida kalit, til, versiya bo'yicha saqlanadi; admin paneldan tahrirlanadi va A/B test qilinadi.
- **Kesh:** kunlik maslahat Redis'da 24 soat; uzun system promptlar uchun provayderning prompt caching imkoniyati.
- **Kuzatuv:** har so'rov uchun funksiya, model, kirish/chiqish tokenlari, narx (USD), kechikish, natija (qabul/rad) → `ai_usage`; Micrometer metrikalari va Grafana paneli.

### 6.4. Limitlar va xarajat nazorati

| Parametr | Free | Premium |
| --- | --- | --- |
| AI murabbiy xabarlari | 10 / kun | 200 / kun (fair use) |
| Maqsad dekompozitsiyasi | 3 / oy | Cheksiz (fair use) |
| Haftalik reja generatsiyasi | 1 / hafta | Cheksiz |
| Tabiiy til parseri | 30 / kun | 300 / kun |
| Sharh va moliyaviy tahlil | — | Bor |

- Rate limit: Bucket4j + Redis (foydalanuvchi va IP bo'yicha).
- Global oylik AI byudjeti (USD) va foydalanuvchi boshiga chegara; 80% da adminga ogohlantirish, 100% da arzon modelga o'tish.
- Limit tugaganda: tushunarli xabar, qolgan vaqt va Premium taklifi.

### 6.5. Dekompozitsiya javobi sxemasi (namuna)

```json
{
  "vision": "2046-yilda o'z stomatologiya klinikam bor, 20 xodim",
  "longTermGoals": [
    {"title": "Stomatolog sertifikatini olish", "lifeArea": "CAREER", "targetYear": 2031,
     "metric": {"type": "BOOLEAN"}}
  ],
  "yearlyGoals": [
    {"title": "Tibbiyot institutiga kirish", "year": 2027, "parentIndex": 0}
  ],
  "quarterlyKeyResults": [
    {"title": "Biologiya testlarida 85% natija", "quarter": "2027-Q1", "parentIndex": 0,
     "metric": {"type": "PERCENT", "start": 60, "target": 85}}
  ],
  "firstWeekTasks": [
    {"title": "Biologiya: 1-bob konspekt", "durationMin": 60, "day": "MONDAY", "time": "19:00"}
  ],
  "savingsGoal": {"title": "Klinika uchun boshlang'ich kapital", "amount": 500000000, "currency": "UZS"}
}
```

### 6.6. AI sifatini baholash

- 200 ta o'zbekcha, 100 ta ruscha test so'rovi (golden set) — har relizdan oldin avtomatik baholanadi.
- Mezonlar: JSON validligi ≥ 99%, AI takliflarini qabul qilish ≥ 60%, birinchi token ≤ 2 s, to'liq javob p95 ≤ 15 s.
- Foydalanuvchi har bir AI javobini "foydali / foydasiz" deb baholaydi; salbiy baholar admin panelda ko'rib chiqiladi.

### 6.7. Kitob metodlari bo'yicha AI ssenariylari

AI murabbiy 3.3-bo'limdagi metodlarni savol-javob mashqlari sifatida olib boradi; har ssenariy natijasi oddiy taklif kabi tasdiqlashdan o'tadi.

| ID | Ssenariy | Nima qiladi | Model darajasi | Bosqich |
| --- | --- | --- | --- | --- |
| AI-13 | Missiya ustasi | "80 yoshdagi tavalludim" mashqi savollari → 3–5 jumlali missiya bayonoti va qadriyatlar ro'yxati | Kuchli | MVP |
| AI-14 | Odisseya rejalari | Foydalanuvchi javoblaridan 3 ta 5 yillik variant qoralamasi, har biri uchun 3 ta savol va 4 shkala bo'yicha boshlang'ich baho; tanlangan variantni maqsadlarga aylantiradi (AI-03 bilan) | Kuchli | MVP |
| AI-15 | Qayta shakllantirish murabbiyi | To'siqni o'zgartirsa bo'ladigan / bo'lmaydiganga ajratadi; ta'sir doirasidagi bitta aniq qadamni taklif qiladi | Kuchli | v1.1 |
| AI-16 | Odat dizayneri | Maqsaddan shaxsiyat jumlasi, signal (vaqt + joy), minimal versiya, zanjir joyi va muhit bo'yicha 2–3 maslahat chiqaradi | Yengil | MVP |
| AI-17 | Energiya tahlilchisi | Bir haftalik energiya/qiziqish belgilaridan qaysi faoliyat, muhit va odamlar energiya berishini aniqlaydi | Kuchli | v1.1 |
| AI-18 | Katta toshlar rejalovchisi | Rollar va maqsadlardan haftaning katta toshlarini taklif qiladi, avval ularni kalendarga joylaydi (AI-05 ning bir qismi) | Kuchli | MVP |

Promptlar kitob matnlarini emas, metodlarning o'z so'zlarimizdagi tavsifini ishlatadi; kitoblardan iqtiboslar ilovada ko'rsatilmaydi.

## 7. Admin panel (backend UI)

Admin panel — Angular 22 asosidagi veb-ilova; 10 ta bo'lim orqali foydalanuvchilar, obunalar, AI va kontent boshqariladi, shaxsiy kontent esa ko'rsatilmaydi.

| Bo'lim | Funksiyalar |
| --- | --- |
| Dashboard | DAU/WAU/MAU, yangi ro'yxatdan o'tishlar, D1/D7/D30 retention kogortalari, Premium soni, MRR, AI so'rovlar soni va xarajati (USD), xatolar soni, sinxron muvaffaqiyati |
| Foydalanuvchilar | Qidiruv (telefon, email, ID); profil meta-ma'lumoti (ro'yxat sanasi, til, tarif, qurilmalar, oxirgi faollik, AI limit sarfi); bloklash, Premium berish/olish, sessiyalarni yakunlash, akkauntni o'chirish so'rovlari |
| Obunalar va to'lovlar | Tariflar va narxlar, promo-kodlar, sinov muddati; to'lovlar ro'yxati (Google Play, Click, Payme, Uzum), holatlar, qaytarishlar, webhook loglari |
| AI boshqaruvi | Provayderlar va API kalitlari (shifrlangan, faqat Super admin); model routing (funksiya → model); prompt versiyalari, A/B test; tarif limitlari; xarajat paneli (kun / model / funksiya); salbiy baholangan javoblar; golden set natijalari |
| Kontent | Hayot sohalari, maqsad shablonlari, moliya kategoriyalari, iqtiboslar, onboarding savollari — 3 tilda tarjimalar bilan |
| Kommunikatsiya | Push kampaniyalar (segment, til, vaqt, A/B), ilova ichidagi bannerlar va e'lonlar |
| Qo'llab-quvvatlash | Ilova ichidan kelgan murojaatlar, holatlar, javob shablonlari, SLA taymeri |
| Analitika | Funnel: o'rnatish → onboarding → birinchi maqsad → birinchi haftalik reja → Premium; funksiyalar ishlatilishi; A/B natijalari |
| Tizim | Feature flag'lar, ilova versiyalari va majburiy yangilash, texnik xizmat rejimi, valyuta kurslari holati |
| Xavfsizlik | Admin foydalanuvchilar, rollar va permission'lar (RBAC), majburiy 2FA (TOTP), audit log (kim, nima, qachon, IP), kirish urinishlari |

**UI talablari:** asosiy ekran ≥ 1280 px, planshet uchun moslashuvchan; yorug' va qorong'i mavzu; o'zbek, rus, ingliz tillari; jadvallarda filtr, saralash, sahifalash va CSV eksport; har bir xavfli amal (bloklash, o'chirish, Premium olish) tasdiqlash oynasi va izoh maydoni bilan.

## 8. Nofunksional talablar

Asosiy chegaralar: API p95 < 300 ms, ilova sovuq ishga tushishi < 2 s, oylik mavjudlik 99.5%, MVP 50 000 foydalanuvchiga mo'ljallangan.

| Kategoriya | Talab |
| --- | --- |
| Unumdorlik (API) | AI'siz endpointlar p95 < 300 ms, p99 < 800 ms |
| Unumdorlik (ilova) | Sovuq start < 2 s (o'rta darajali Android, 4 GB RAM); ro'yxatlar 60 fps; lokal DB so'rovlari < 50 ms |
| AI | Birinchi token ≤ 2 s; to'liq javob p95 ≤ 15 s |
| Mavjudlik | MVP: 99.5% / oy; 1 yildan keyin: 99.9% |
| Masshtab | MVP: 50 000 ro'yxatdan o'tgan, 5 000 bir vaqtdagi foydalanuvchi; API stateless, gorizontal kengayadi |
| Offline | Barcha CRUD internetsiz; 30 kungacha offline o'zgarishlar sinxronlanadi |
| Qurilmalar | Android: minSdk 26 (Android 8.0), targetSdk 36 (Google Play talabi), compileSdk 37; iOS 16+ (2-bosqich) |
| Ilova hajmi | Yuklab olish hajmi < 30 MB |
| Batareya | Fon sinxroni WorkManager orqali, kuniga ≤ 4 marta + o'zgarish bo'lganda |
| Lokalizatsiya | uz-Latn, ru, en; mahalliy sana/son formatlari (1 250 000 so'm); o'zbek lotinidagi ʻ belgisi to'g'ri ko'rsatiladi |
| Qulaylik (a11y) | WCAG 2.2 AA kontrast, TalkBack/VoiceOver yorliqlari, shrift 200% gacha kattalashganda buzilmaydi, minimal bosish maydoni 48 dp |
| Ishonchlilik | Crash-free sessiyalar ≥ 99.5%; ANR < 0.47% (Play chegarasidan past) |
| Zaxira nusxa | PostgreSQL PITR; kunlik to'liq backup, 30 kun saqlash; RPO ≤ 15 daqiqa, RTO ≤ 4 soat |
| Kuzatuv | Markaziy loglar, tracing (OpenTelemetry), metrikalar, alertlar (Telegram/Email) |
| Xavfsizlik standartlari | Backend: OWASP ASVS 4 L2; mobil: OWASP MASVS-L1 (moliya modullari uchun L2 elementlari) |
| Kod sifati | Domen qatlami unit test qamrovi ≥ 70%; statik tahlil (Detekt, ktlint, SpotBugs/Error Prone); CI'da har PR uchun tekshiruv |

## 9. Texnologiyalar steki va versiyalar

Versiyalar 2026-yil 23-noyabr holatiga rasmiy manbalardan tekshirildi; faqat barqaror (stable) relizlar tanlandi, beta versiyalar ishlatilmaydi. Loyiha boshlanishida patch versiyalar yangilanadi.

### 9.1. Mobil (KMP)

| Vazifa | Texnologiya | Versiya | Izoh |
| --- | --- | --- | --- |
| Til | [Kotlin](https://kotlinlang.org/docs/whatsnew2420.html) | 2.4.20 | 7-sentabr 2026; 2.4.0 da context parameters barqaror bo'ldi |
| UI | [Compose Multiplatform](https://kotlinlang.org/docs/multiplatform/whats-new-compose-112.html) | 1.12.2 | 1.13 hozircha beta — kutiladi |
| Dizayn komponentlari | [Compose Material 3](https://developer.android.com/blog/posts/jetpack-compose-november-2026-release) | 1.5 | Expressive komponentlar barqaror |
| Navigatsiya | [Navigation 3](https://developer.android.com/jetpack/androidx/releases/navigation3) | 1.2.0 | KMP deep link qo'llab-quvvatlanadi |
| Lokal baza | [Room 3 (KMP)](https://developer.android.com/jetpack/androidx/releases/room3) | 3.0.3 | KSP `2.3.14`, `sqlite-bundled:2.7.1`, coroutines-first |
| Tarmoq | [Ktor Client](https://blog.jetbrains.com/ktor/2026/09/18/ktor-3-6-0-is-now-available/) | 3.6.1 | OkHttp (Android/JVM), Darwin (iOS), ContentNegotiation |
| DI | [Koin](https://insert-koin.io/docs/support/releases) | 4.2.2 | LTS liniya |
| Serializatsiya | kotlinx.serialization | 1.12.0 | JSON |
| Sana-vaqt | kotlinx-datetime | 0.7.1 | Vaqt zonalari |
| Sozlamalar | DataStore (KMP) | keyingi qadam | Hozircha UI state/sozlamalar `composeApp` ichida |
| Rasm | Coil 3 | keyingi qadam | KMP |
| Fon ishlari | WorkManager (Android) | keyingi qadam | Sinxron, eslatmalar |
| Vidjetlar | Jetpack Glance | so'nggi | v1.1 |
| Push | Firebase Cloud Messaging | keyingi qadam | iOS: APNs orqali FCM |
| Crash | Firebase Crashlytics (Android), keyin Sentry KMP | — |  |
| Build | [Android Gradle Plugin](https://developer.android.com/build/releases/gradle-plugin) | 9.5.0 | Gradle `9.7.0`; `compileSdk 37`, `targetSdk 36`, `minSdk 26` |

### 9.2. Backend

| Vazifa | Texnologiya | Versiya | Izoh |
| --- | --- | --- | --- |
| Til | Java (LTS) | 25 | [Java 27](https://blogs.oracle.com/java/post/the-arrival-of-java-27) (15.09.2026) LTS emas, shuning uchun 25 LTS |
| Freymvork | [Spring Boot](https://endoflife.ai/spring-boot/4.2) | 4.2.0 | 19.11.2026; OSS qo'llab-quvvatlash 2027-yil dekabrigacha. Muammo bo'lsa — 4.1.x |
| Asos | Spring Framework / Security | 7.1 / 7.x | API versioning, JSpecify null-safety, Jackson 3 |
| Modullik | Spring Modulith | 2.0.1 | Modul chegaralari (`@NamedInterface`), JPA `event_publication` (`V6`) |
| AI | [Spring AI](https://spring.io/blog/2026/06/12/spring-ai-2-0-0-GA-available-now/) | 2.0.1 | `spring-ai-starter-model-anthropic` + dev fallback |
| Ma'lumotlar bazasi | [PostgreSQL](https://www.postgresql.org/docs/18/release-18-7.html) | 18 (`pgvector/pgvector:pg18`) | + pgvector kengaytmasi |
| Migratsiya | Flyway | `V1`–`V7` | PostgreSQL 18 migratsiyalari |
| Kesh / limit | Valkey (Redis-mos) | `valkey/valkey:8-alpine` | Kesh, rate limit, OTP |
| Fayllar | MinIO (S3-mos) | ixtiyoriy `storage` profili | Presigned URL metadata (`FileController`) |
| API hujjat | springdoc-openapi | 3.0.0 | OpenAPI 3.1 (`/swagger-ui.html`) |
| Test | JUnit 5, ArchUnit `1.4.1`, Spring Modulith Test, H2 (`test` profili) |  |  |
| Build | Gradle `9.7.0` (Kotlin DSL) |  |  |
| Kuzatuv | Micrometer + Prometheus (`infra/prometheus.yml`) |  | `/actuator/prometheus` |
| Konteyner | Docker, Docker Compose (`infra/docker-compose.yml`); keyin Kubernetes |  |  |

### 9.3. Admin panel

| Vazifa | Texnologiya | Versiya | Izoh |
| --- | --- | --- | --- |
| Freymvork | [Angular](https://blog.ninja-squad.com/2026/07/29/what-is-new-angular-22.1) | 22.3.0 | Lazy-loaded sahifalar, Signals |
| Til | TypeScript | ~6.0.2 | Angular 22 talab qiladi |
| UI | Angular Material + CDK | 22.3.0 | "Ufq" CSS tokenlari, yorug'/qorong'i mavzu |
| Grafiklar | Apache ECharts (`echarts` / `ngx-echarts`) | `6.1.0` / `22.0.0` | Lazy dynamic import orqali yuklanadi |
| Test | Vitest | `5.1.1` | `ng test --watch=false` |
| Runtime | Node.js | 24 / 26 | `admin/Dockerfile` da `node:24-alpine` |

### 9.4. AI va tashqi xizmatlar

| Vazifa | Xizmat | Izoh |
| --- | --- | --- |
| LLM (asosiy) | Anthropic Claude: `claude-sonnet-5-5`, `claude-haiku-5-5` | Spring AI Anthropic moduli |
| LLM (zaxira) | OpenAI yoki Google Gemini | Avtomatik fallback |
| Embedding | Ko'p tilli embedding modeli | 0-bosqichda PoC bilan tanlanadi |
| STT (ovoz) | O'zbek tilini qo'llovchi STT provayderi | v1.1; PoC bilan tanlanadi |
| SMS | Eskiz yoki Play Mobile | OTP |
| To'lov | Google Play Billing; Click, Payme, Uzum (veb) | 16-bo'lim |
| Valyuta kurslari | O'zbekiston Markaziy banki (cbu.uz) | Kuniga 1 marta |
| CI/CD | GitHub Actions, Gradle Play Publisher |  |

## 10. Tizim arxitekturasi

Mobil ilova va admin panel bitta Spring Boot backend'ga HTTPS orqali ulanadi; backend PostgreSQL, Redis, MinIO va 5 ta tashqi xizmat bilan ishlaydi.

&#91;embedded content: Tizim arxitekturasi · 2 klient, 12 modul, 4 ombor, 5 tashqi xizmat\]

AI moduli ajratib ko'rsatilgan: LLM provayderga yagona kirish nuqtasi shu modul, mobil ilova LLM bilan to'g'ridan-to'g'ri ishlamaydi va API kalitlari faqat serverda turadi.

## 11. Mobil ilova arxitekturasi (KMP) va offline sinxronizatsiya

Ilova Clean Architecture + MVI (bir tomonlama ma'lumot oqimi) asosida quriladi; kodning 85–90% `commonMain`da bo'ladi, shuning uchun iOS versiyasi asosan UI sozlash va platformaga xos qismlardan iborat bo'ladi.

### 11.1. Qatlamlar

1. **UI (Compose Multiplatform)** — ekranlar faqat `UiState`ni chizadi va `Intent` yuboradi.
2. **ViewModel** — `StateFlow<UiState>`, intentlarni use case'larga uzatadi (androidx lifecycle-viewmodel KMP).
3. **Domain** — use case'lar, entity'lar, biznes qoidalar (progress hisoblash, byudjet qoldig'i, streak). Platformadan mustaqil, to'liq unit test qilinadi.
4. **Data** — repository'lar: lokal manba (Room 3) asosiy, masofaviy manba (Ktor) sinxron uchun.
5. **Platforma (expect/actual)** — biometriya, bildirishnomalar, kamera/galereya, ovoz yozish, kalendar, billing, xavfsiz saqlash (Keystore / Keychain).

### 11.2. Gradle modullari (amalda yaratilgan monorepo tuzilmasi)

AGP `9.5.0` da `com.android.application` va `kotlin("multiplatform")` bir modulda qo'llanmasligi sababli Android kirish nuqtasi `androidApp/` ga ajratildi, KMP umumiy UI va DI esa `composeApp/` da joylashtirildi:

```text
mobile/
├─ androidApp/                # Android Application (MainActivity, Manifest, targetSdk 36)
├─ composeApp/                # KMP umumiy UI kirish nuqtasi, Koin DI, 5-tab navigatsiya
├─ core/
│  ├─ designsystem/           # "Ufq" tema, rang tokenlari, komponentlar
│  ├─ common/                 # MviStore, UuidV7, MoneyFormatter
│  ├─ database/               # Room 3 (3.0.3): entity, DAO, outbox, platform builderlar
│  ├─ network/                # Ktor 3.6.1 client, DTOlar
│  └─ sync/                   # Outbox push/pull sinxron dvigateli
└─ feature/
   ├─ auth/                   # Login (OTP / Mehmon) + Onboarding (4-shkala + missiya)
   ├─ today/                  # Bugun ekrani (MIT, odatlar, maqsadlar, kunlik moliya, FAB)
   ├─ planner/                # Haftalik reja (Q2, katta toshlar) + Haftalik sharh
   ├─ goals/                  # Maqsad daraxti + Hayot xaritasi (8 soha) + Odisseya
   ├─ habits/                 # Odat ustasi (4 qonun)
   ├─ finance/                # Tranzaksiyalar, o'zbekcha tabiiy til parseri, byudjet va jamg'arma
   └─ ai-coach/               # AI murabbiy suhbat va taklifni tasdiqlash kartasi
```

Har bir `feature` modulida MVI (`MviStore`) + Compose Multiplatform ekranlar joylashgan; `feature:today` odat yaratish dialogi uchun `feature:habits` dan foydalanadi, qolgan feature'lar faqat `core/*` orqali bog'langan. Har bir KMP modulida `jvm()` targeti ham qo'shilgan (Android emulyatorisiz tezkor `jvmTest` o'tkazish uchun).

### 11.3. Offline-first sinxronizatsiya

1. **Yagona haqiqat manbai — lokal baza.** UI faqat Room'dan `Flow` orqali o'qiydi; tarmoq javobi kutilmaydi.
2. **Har bir yozuvda:** `id` (UUID v7, klientda yaratiladi), `version` (server beradi), `updatedAt`, `deletedAt` (soft delete), `deviceId`.
3. **Lokal yozish + outbox:** har bir o'zgarish bitta tranzaksiyada jadvalga va `outbox`ga (entity, id, op, payload, `changeId`) yoziladi.
4. **Push:** `POST /api/v1/sync/push` — 500 tagacha o'zgarish paketi; server `changeId` bo'yicha idempotent (takror yuborilsa ikki marta yozilmaydi).
5. **Pull:** `GET /api/v1/sync/pull?cursor=` — serverdagi monoton `server_seq` bo'yicha o'zgarishlar va keyingi kursor.
6. **Konflikt:** matnli maydonlar — maydon darajasida last-write-wins (server vaqti bo'yicha); hisoblanadigan qiymatlar (progress, balans, streak) klientdan qabul qilinmaydi, serverda qayta hisoblanadi; o'chirilgan yozuvni tahrirlash — o'chirish ustun, `conflict_log`ga yoziladi.
7. **Qachon ishga tushadi:** ilova ochilganda, o'zgarishdan 5 s keyin (debounce), WorkManager orqali har 6 soatda, server "sync" silent push yuborganda.
8. **Mehmon → akkaunt:** ro'yxatdan o'tganda lokal ma'lumot to'liq outbox sifatida serverga yuboriladi.

### 11.4. Xavfsizlik (mobil)

- Access/refresh tokenlar Android Keystore (iOS: Keychain) bilan shifrlangan holda saqlanadi.
- Lokal bazani shifrlash (SQLCipher-mos driver) — 0-bosqichda PoC, unumdorlik o'lchanadi.
- Moliya ekranlarida skrinshotni taqiqlash (ixtiyoriy sozlama), R8 obfuskatsiya, root aniqlanganda ogohlantirish.
- Play Integrity API tokeni login va AI so'rovlarida yuboriladi.

### 11.5. Navigatsiya

Pastki panel 5 ta tab: **Bugun · Reja · Maqsadlar · Moliya · AI**. Profil va sozlamalar — "Bugun" ekranining yuqori o'ng burchagidagi avatar orqali. Navigation 3 back stack'i state sifatida saqlanadi, deep link'lar (bildirishnomadan vazifaga o'tish) qo'llab-quvvatlanadi.

## 12. Backend arxitekturasi (Spring Boot)

Backend — Spring Modulith asosidagi modulli monolit: bitta deploy qilinadigan ilova, ichida 12 ta qat'iy chegaralangan modul; keyinchalik yuklama oshsa, AI yoki notification modulini alohida servisga ajratish oson.

### 12.1. Modullar

| Modul | Mas'uliyat |
| --- | --- |
| identity | OTP, Google/Apple login, JWT, refresh token rotatsiyasi, qurilmalar, sessiyalar |
| profile | Profil, sozlamalar, hayot sohalari, hayot g'ildiragi baholari |
| planning | Vizyon, maqsadlar daraxti, milestone, check-in, davr rejalari, vazifalar, odatlar, sharhlar; progress hisoblash |
| finance | Hisoblar, tranzaksiyalar, kategoriyalar, byudjetlar, jamg'arma, qarzlar, valyuta kurslari |
| journal | Kundalik va refleksiya (shifrlangan) |
| ai | ChatClient orkestratsiyasi, tool'lar, promptlar, xotira, RAG, limitlar, usage |
| sync | Push/pull, idempotentlik, `server_seq`, konflikt jurnali |
| notification | FCM/APNs, rejalashtirilgan xabarlar, kampaniyalar |
| billing | Tariflar, obunalar, Google Play RTDN, Click/Payme/Uzum webhooklar, entitlement |
| files | MinIO, presigned URL, rasm siqish |
| analytics | Mahsulot hodisalari, agregatlar (admin dashboard) |
| admin | Admin API, RBAC, 2FA, audit log, feature flag'lar |

Modullar bir-birining ichki klasslariga murojaat qilmaydi: faqat public `api` paketi va domen hodisalari (masalan `TaskCompleted`, `TransactionCreated`, `SubscriptionActivated`). Bu ArchUnit va Spring Modulith verify testlari bilan CI'da tekshiriladi.

### 12.2. Modul ichidagi tuzilma

```text
uz.mylive.planner.finance
├─ api/              # boshqa modullar uchun ochiq interfeys va hodisalar
├─ web/              # REST controller, DTO, mapper
├─ application/      # use case / servislar, tranzaksiya chegarasi
├─ domain/           # entity, value object (Money), qoidalar
└─ infrastructure/   # JPA repository, tashqi klientlar (CBU kurslari)
```

### 12.3. Asosiy texnik qarorlar

- **Virtual threads** yoqilgan (`spring.threads.virtual.enabled=true`) — AI va tashqi API kutishlarida oqimlar bloklanmaydi.
- **API versiyalash** Spring Framework 7 ning o'rnatilgan imkoniyati bilan: `/api/v1/...`.
- **Xatolar** RFC 9457 Problem Details formatida, xato kodlari 3 tilda tarjima qilinadi.
- **Validatsiya:** Jakarta Validation; **null-safety:** JSpecify; **JSON:** Jackson 3.
- **Hodisalar:** Spring Modulith event publication registry — hodisa DB'ga yoziladi, ishlov xato bersa qayta uriniladi (transactional outbox).
- **Rejalashtirilgan ishlar:** `@Scheduled` + ShedLock (bir nechta instansiyada faqat bittasi bajaradi): valyuta kurslari, takrorlanuvchi tranzaksiyalar, eslatmalar, AI byudjet nazorati.
- **Tashqi API'lar:** HTTP Service Clients (`@HttpExchange`) — CBU, SMS shlyuzi, to'lov tizimlari.
- **Pul:** `Money(amount: BigDecimal, currency)` value object; DB'da `NUMERIC(19,2)` + `CHAR(3)`; hisobotlar uchun asosiy valyutadagi qiymat ham saqlanadi.
- **Vaqt:** DB'da `timestamptz` (UTC); foydalanuvchi vaqt zonasi profilda (standart `Asia/Tashkent`).

### 12.4. Joylashtirish (deployment)

- Docker image (Spring Boot buildpacks), reverse proxy (Nginx yoki Traefik) TLS bilan.
- Muhitlar: `dev`, `staging`, `production`; har biri alohida DB va kalitlar.
- Production minimal: 2 ta API instansiya (2 vCPU / 4 GB), PostgreSQL primary + replica, Redis, MinIO; Grafana stack.
- CI/CD (GitHub Actions): test → statik tahlil → image → staging deploy → smoke test → qo'lda tasdiqlangandan keyin production. Flyway migratsiyalari avtomatik, faqat orqaga mos (expand-contract) o'zgarishlar.

## 13. Ma'lumotlar bazasi modeli

PostgreSQL 18 da 9 ta guruhga bo'lingan \~40 ta jadval; foydalanuvchiga tegishli har bir jadvalda `id UUID` (v7), `user_id`, `created_at`, `updated_at`, `deleted_at`, `version` maydonlari va `(user_id, updated_at)` indeksi bor.

| Guruh | Jadval | Asosiy maydonlar |
| --- | --- | --- |
| Identity | users | phone, email, auth\_provider, status (ACTIVE/BLOCKED/DELETED), plan, created\_at |
| Identity | user\_devices | user\_id, platform, fcm\_token, app\_version, last\_seen\_at |
| Identity | refresh\_tokens | user\_id, device\_id, token\_hash, family\_id, expires\_at, revoked\_at |
| Profile | user\_profiles | name, birth\_year, locale, timezone, base\_currency, week\_start, coach\_style, ai\_finance\_consent |
| Profile | life\_areas | user\_id, code, name, icon, color, sort\_order |
| Profile | life\_wheel\_scores | user\_id, area\_id, score (1–10), assessed\_at |
| Planning | visions | user\_id, area\_id, statement, horizon\_year, image\_file\_ids |
| Planning | goals | user\_id, parent\_id, level (VISION, LONG\_TERM, YEARLY, QUARTERLY, MONTHLY, WEEKLY), area\_id, title, description, why, metric\_type, start\_value, target\_value, current\_value, unit, start\_date, due\_date, status, priority, weight, progress, source (USER/AI/TEMPLATE) |
| Planning | goal\_checkins | goal\_id, value, note, checked\_at |
| Planning | milestones | goal\_id, title, due\_date, done\_at |
| Planning | plan\_periods | user\_id, period\_type (YEAR/QUARTER/MONTH/WEEK/DAY), period\_start, priorities (JSONB), review (JSONB), ai\_summary |
| Planning | tasks | user\_id, goal\_id, plan\_period\_id, parent\_task\_id, title, notes, due\_date, start\_time, duration\_min, priority, quadrant, status, rrule, completed\_at, sort\_order |
| Planning | task\_reminders | task\_id, remind\_at, channel |
| Planning | habits | user\_id, goal\_id, title, frequency\_type, days\_mask, times\_per\_week, target\_count, unit, reminder\_time, streak\_current, streak\_best |
| Planning | habit\_logs | habit\_id, log\_date, count, status (DONE/SKIPPED/FROZEN) |
| Journal | journal\_entries | user\_id, entry\_date, mood, content\_enc, gratitude\_enc |
| Finance | accounts | user\_id, type (CASH/CARD/BANK/WALLET/SAVINGS), name, currency, opening\_balance, balance, last4, color, archived |
| Finance | categories | user\_id (NULL = tizim), type (INCOME/EXPENSE), parent\_id, name, icon, color |
| Finance | transactions | user\_id, account\_id, type (INCOME/EXPENSE/TRANSFER), amount, currency, amount\_base, fx\_rate, category\_id, occurred\_at, note, tags, goal\_id, transfer\_account\_id, receipt\_file\_id, source (MANUAL/AI/IMPORT) |
| Finance | recurring\_transactions | user\_id, template (JSONB), rrule, next\_run\_at |
| Finance | budgets | user\_id, category\_id, period\_month, limit\_amount, currency |
| Finance | savings\_goals | user\_id, goal\_id, account\_id, target\_amount, current\_amount, due\_date |
| Finance | debts | user\_id, counterparty, direction (LENT/BORROWED), amount, paid\_amount, due\_date, status |
| Finance | exchange\_rates | rate\_date, currency, rate\_to\_uzs, source |
| AI | ai\_conversations | user\_id, title, feature, created\_at |
| AI | ai\_messages | conversation\_id, role, content, tool\_calls (JSONB), tokens\_in, tokens\_out |
| AI | ai\_suggestions | user\_id, type, payload (JSONB), status (PENDING/ACCEPTED/REJECTED/EDITED), resolved\_at |
| AI | ai\_usage | user\_id, feature, provider, model, tokens\_in, tokens\_out, cost\_usd, latency\_ms, outcome |
| AI | ai\_prompts | key, locale, version, text, model, is\_active |
| AI | ai\_embeddings | user\_id, source\_type, source\_id, embedding vector(N), content\_hash |
| Sync | sync\_changes | server\_seq (BIGSERIAL), user\_id, entity, entity\_id, op, changed\_at |
| Sync | processed\_changes | change\_id, user\_id, processed\_at |
| Billing | plans | code, name, period, price, currency, features (JSONB) |
| Billing | subscriptions | user\_id, plan\_id, provider (GOOGLE\_PLAY/CLICK/PAYME/UZUM/APP\_STORE/PROMO), status, current\_period\_end, auto\_renew |
| Billing | payments | subscription\_id, provider, external\_id, amount, currency, status, raw (JSONB) |
| Billing | promo\_codes | code, plan\_id, days, max\_uses, used\_count, expires\_at |
| Notification | notification\_jobs, push\_campaigns | user/segment, type, payload, send\_at, status |
| Admin | admin\_users, roles, permissions, role\_permissions | email, totp\_secret\_enc, role\_id |
| Admin | audit\_logs | admin\_id, action, entity, entity\_id, before/after (JSONB), ip, created\_at |
| Admin | feature\_flags, app\_versions, goal\_templates, quotes, support\_tickets | Kontent va tizim sozlamalari |
| Analytics | events (oylik partition) | user\_id, name, props (JSONB), occurred\_at |

**Kitob metodlari uchun qo'shimcha jadvallar va maydonlar:**

| Guruh | Jadval / maydon | Asosiy maydonlar |
| --- | --- | --- |
| Profile | roles | user\_id, name, icon, sort\_order (FR-BOOK-18) |
| Profile | life\_dashboard\_scores | user\_id, health, work, play, love (0–100), assessed\_at (FR-BOOK-01) |
| Profile | mission\_statements | user\_id, text, values (JSONB), eulogy\_answers\_enc, version (FR-BOOK-15) |
| Planning | visions (+ maydon) | workview\_text, lifeview\_text, coherence\_notes (FR-BOOK-02) |
| Planning | odyssey\_plans | user\_id, variant (1/2/3), title, timeline (JSONB, yillar bo'yicha), questions (JSONB), resources, likeability, confidence, coherence (0–100), is\_chosen (FR-BOOK-04) |
| Planning | experiments | user\_id, odyssey\_plan\_id, question, method (CONVERSATION/EXPERIENCE), who\_where, result, insight, status (FR-BOOK-05) |
| Planning | decisions | user\_id, title, options (JSONB), criteria (JSONB), chosen\_option, reason, review\_at (FR-BOOK-06) |
| Planning | tasks (+ maydon) | role\_id, energy (−1/0/+1), engagement (1–5), is\_big\_rock, type (TASK/EXPERIMENT) (FR-BOOK-03, 16) |
| Planning | habits (+ maydon) | role\_id, kind (BUILD/BREAK), identity\_statement, cue\_time, cue\_place, stack\_after\_habit\_id, minimal\_version, bundle\_with, reward, clean\_days (FR-BOOK-08–13) |
| Planning | habit\_audit\_items | user\_id, name, rating (PLUS/MINUS/NEUTRAL), converted\_habit\_id (FR-BOOK-12) |
| Planning | plan\_periods.review (JSONB) | failures \[{text, kind, lesson}\], influence\_items, concern\_items, renewal {physical, mental, social, spiritual} (FR-BOOK-07, 14, 17) |

**Indekslar:** `goals(user_id, parent_id)`, `tasks(user_id, due_date)`, `transactions(user_id, occurred_at DESC)`, `habit_logs(habit_id, log_date)` unikal, `sync_changes(user_id, server_seq)`, `ai_embeddings` uchun HNSW.

**Shifrlash:** `journal_entries.content_enc`, `gratitude_enc`, `admin_users.totp_secret_enc` — ilova darajasida AES-256-GCM; kalitlar Vault/KMS'da, DB bilan birga saqlanmaydi.

## 14. REST API spetsifikatsiyasi

Mobil API `/api/v1`, admin API `/api/admin/v1`; JSON, JWT Bearer, xatolar RFC 9457, ro'yxatlarda kursorli sahifalash, yaratuvchi POST'larda `Idempotency-Key` sarlavhasi. To'liq sxema springdoc orqali OpenAPI 3.1 (`/v3/api-docs`, staging'da Swagger UI).

### 14.1. Mobil API

| Metod | Endpoint | Tavsif |
| --- | --- | --- |
| POST | /auth/otp/request | Telefon raqamiga OTP yuborish |
| POST | /auth/otp/verify | OTP → access (15 daq) + refresh (30 kun) token |
| POST | /auth/google | Google ID token → tokenlar |
| POST | /auth/refresh | Refresh token rotatsiyasi |
| POST | /auth/logout | Joriy qurilma sessiyasini yopish |
| GET / PATCH | /me | Profil va sozlamalar |
| DELETE | /me | Akkauntni o'chirish (30 kun ichida qaytarish mumkin) |
| GET / PUT | /me/life-areas | Hayot sohalari |
| POST | /me/life-wheel | Hayot g'ildiragi baholari |
| GET / POST | /visions | Vizyonlar |
| GET | /goals?level=&status=&areaId= | Maqsadlar ro'yxati |
| POST | /goals | Maqsad yaratish |
| GET / PATCH / DELETE | /goals/{id} | Bitta maqsad |
| GET | /goals/{id}/tree | Maqsad va barcha bola elementlari |
| POST | /goals/{id}/checkins | Progress qiymati kiritish |
| GET | /plans/{periodType}/{date} | Davr rejasi, masalan `/plans/WEEK/2026-11-23` |
| PUT | /plans/{periodType}/{date} | Ustuvorliklar va sharh |
| GET / POST | /tasks?from=&to=&goalId= | Vazifalar |
| PATCH / DELETE | /tasks/{id} | Vazifani tahrirlash, ko'chirish |
| POST | /tasks/{id}/complete | Bajarildi deb belgilash |
| GET / POST | /habits | Odatlar |
| POST | /habits/{id}/logs | Odat check-in'i |
| GET / POST | /journal?from=&to= | Kundalik |
| GET / POST | /accounts | Hisoblar |
| GET | /transactions?from=&to=&categoryId=&accountId=&cursor= | Tranzaksiyalar |
| POST / PATCH / DELETE | /transactions\[/{id}\] | Tranzaksiya CRUD |
| GET / POST | /categories | Kategoriyalar |
| GET / PUT | /budgets/{yyyy-MM} | Oylik byudjet |
| GET / POST | /savings-goals, /debts | Jamg'arma va qarzlar |
| GET | /finance/summary?period=DAY\|MONTH\|YEAR&date= | Daromad, xarajat, balans, kategoriyalar |
| GET | /fx-rates?date= | Valyuta kurslari |
| POST | /sync/push | Outbox paketini yuborish |
| GET | /sync/pull?cursor=&limit= | Server o'zgarishlarini olish |
| POST | /ai/chat | Murabbiy bilan suhbat (SSE stream) |
| GET | /ai/conversations | Suhbatlar tarixi |
| POST | /ai/vision-wizard | Vizyon qoralamasi |
| POST | /ai/goals/decompose | Maqsadni bosqichlarga bo'lish |
| POST | /ai/goals/{id}/smart-check | SMART tekshiruv |
| POST | /ai/plans/week | Haftalik reja taklifi |
| POST | /ai/parse | Tabiiy til → qoralama yozuv |
| POST | /ai/reviews/{periodType} | Haftalik/oylik sharh |
| POST | /ai/suggestions/{id}/accept \| reject | Taklifni qabul qilish yoki rad etish |
| GET | /ai/usage | Qolgan limitlar |
| GET | /billing/plans | Tariflar |
| POST | /billing/google/verify | Google Play purchase token tekshiruvi |
| POST | /devices | FCM token ro'yxatdan o'tkazish |
| POST | /support/tickets | Murojaat yuborish |

Kitob metodlari uchun qo'shimcha endpointlar: `GET/POST /me/dashboard`, `GET/PUT /me/mission`, `GET/PUT /me/roles`, `GET/POST /odyssey-plans`, `POST /odyssey-plans/{id}/choose`, `GET/POST /experiments`, `GET/POST /decisions`, `GET/POST /habits/audit`; AI: `POST /ai/mission`, `POST /ai/odyssey`, `POST /ai/habits/design`, `POST /ai/reframe`, `POST /ai/energy-insights`.

Serverdan serverga: `POST /billing/webhooks/google-rtdn` (Pub/Sub push), `POST /billing/webhooks/{click|payme|uzum}` — imzo tekshiriladi, IP allowlist.

### 14.2. Admin API (`/api/admin/v1`, alohida JWT + 2FA)

`/dashboard/metrics`, `/users`, `/users/{id}/block`, `/users/{id}/premium`, `/subscriptions`, `/payments`, `/promo-codes`, `/ai/providers`, `/ai/models`, `/ai/prompts`, `/ai/usage`, `/ai/feedback`, `/content/templates`, `/content/quotes`, `/content/categories`, `/campaigns`, `/tickets`, `/feature-flags`, `/app-versions`, `/admins`, `/roles`, `/audit-logs`.

### 14.3. Namuna: sinxron push

```json
POST /api/v1/sync/push
{
  "deviceId": "0193f2c1-7a3e-7c11-9b2a-5d1e2f3a4b5c",
  "changes": [
    {
      "changeId": "0193f2c4-1b2c-7d3e-8f40-a1b2c3d4e5f6",
      "entity": "transaction",
      "op": "UPSERT",
      "clientUpdatedAt": "2026-11-23T08:15:02Z",
      "data": {
        "id": "0193f2c4-0a1b-7c2d-9e3f-112233445566",
        "type": "EXPENSE", "amount": "45000.00", "currency": "UZS",
        "categoryId": "cat-food", "accountId": "acc-cash",
        "occurredAt": "2026-11-23T08:14:00Z", "note": "Tushlik"
      }
    }
  ]
}

200 OK
{ "accepted": ["0193f2c4-1b2c-7d3e-8f40-a1b2c3d4e5f6"], "rejected": [], "serverSeq": 18234 }
```

### 14.4. Namuna: xato javobi (RFC 9457)

```json
{
  "type": "https://api.example.uz/errors/ai-limit-reached",
  "title": "AI limiti tugadi",
  "status": 429,
  "detail": "Bugungi 10 ta AI xabar ishlatildi. Limit 00:00 da yangilanadi.",
  "code": "AI_LIMIT_REACHED",
  "resetAt": "2026-11-24T00:00:00+05:00"
}
```

## 15. Xavfsizlik, maxfiylik va qonunchilik

Ilova moliya va shaxsiy rejalarni saqlaydi, shuning uchun xavfsizlik "privacy by design" tamoyili bilan quriladi: minimal ma'lumot, shifrlash, adminlar shaxsiy kontentni ko'rmaydi, AI'ga faqat rozilik bilan.

### 15.1. Texnik choralar

| Soha | Chora |
| --- | --- |
| Autentifikatsiya | JWT: access 15 daqiqa, refresh 30 kun, har ishlatilishda rotatsiya; eski refresh qayta kelsa — butun token oilasi bekor qilinadi. Spring Security 7 OAuth2 Resource Server |
| OTP | 6 raqam, 2 daqiqa amal qiladi, 5 urinish; raqam uchun 1 daqiqada 1 ta, kuniga 10 ta; SMS-pumping'ga qarshi Play Integrity va IP limitlari |
| Admin | Majburiy TOTP 2FA, qisqa sessiya (8 soat), ixtiyoriy IP allowlist, har amal audit logda |
| Transport | TLS 1.3, HSTS; mobil ilovada sertifikat pinning (zaxira pin bilan) |
| Saqlash | DB disk shifrlash; kundalik va maxfiy maydonlar AES-256-GCM (ilova darajasida); kalitlar Vault/KMS'da |
| To'lov ma'lumoti | Karta raqami ilovada ham, serverda ham saqlanmaydi; to'lov provayder sahifasida — PCI DSS doirasidan tashqarida |
| Ruxsatlar | Har so'rovda `userId` faqat JWT'dan olinadi; repository'larda majburiy `user_id` filtri; adminlar uchun RBAC |
| Hujumlarga qarshi | Rate limit (Bucket4j + Redis), kiritishni validatsiya qilish, SQL faqat parametrli, CORS faqat admin domeniga |
| Zaifliklar | Dependabot/Renovate, OWASP Dependency-Check, SAST CI'da; relizdan oldin va yiliga 1 marta pentest |
| AI | PII maskalash, prompt injection himoyasi, tool'larda server tomon tekshiruv (6.2) |

### 15.2. O'zbekiston qonunchiligi

- Asosiy hujjat — "Shaxsga doir ma'lumotlar to'g'risida"gi Qonun (O'RQ-547, 2019): ma'lumot subyektining roziligi, maqsadga muvofiq ishlatish, subyekt huquqlari.
- 2026-yil 26-martda qabul qilingan O'RQ-1125 qonuni bilan lokalizatsiya talabi toraytirildi: majburiy ravishda O'zbekistondagi serverlarda saqlash endi faqat biometrik va genetik ma'lumotlar hamda telekom operatorlarining abonent ma'lumotlariga tegishli ([kun.uz](https://kun.uz/en/news/2026/08/04/uzbekistan-approves-49-countries-for-simplified-personal-data-transfers), [Legal500](https://www.legal500.com/developments/thought-leadership/legislative-updates-in-the-field-of-artificial-intelligence-and-personal-data-regulation-uzbekistan/)).
- 2026-yil 29-iyuldagi hukumat qarori bilan soddalashtirilgan transfer uchun 49 ta davlat ro'yxati tasdiqlangan.
- **Qaror (taklif):** asosiy ma'lumotlar bazasini O'zbekistondagi data-markazda joylashtirish — eng xavfsiz yo'l; AI provayderga (xorijda) faqat maskalangan, minimal kontekst yuboriladi va bu alohida rozilikda ko'rsatiladi.
- **Ochiq savol:** AI provayder joylashgan davlat 49 ta davlat ro'yxatida bormi va qanday shartlar talab qilinadi — relizdan oldin yurist tasdiqlashi kerak.

### 15.3. Hujjatlar va platforma talablari

- Maxfiylik siyosati va Foydalanish shartlari — 3 tilda, ilova ichida va veb sahifada.
- Alohida rozilik oynalari: AI xizmatidan foydalanish; AI'ga moliyaviy ma'lumot berish (opt-in).
- Google Play: Data safety formasi; akkauntni o'chirish ilova ichida va veb havola orqali; target API 36.
- Maqsadli auditoriya 16+; ilova bolalarga mo'ljallanmagan (Play Families dasturiga kirmaydi).
- AI javoblarida "Bu moliyaviy, tibbiy yoki yuridik maslahat emas" ogohlantirishi tegishli mavzularda.

## 16. Monetizatsiya

Freemium model: asosiy rejalashtirish va moliya bepul, AI va kengaytirilgan imkoniyatlar Premium'da; taklif narxi oyiga 29 000 so'm yoki yiliga 249 000 so'm (≈28% tejash), 7 kunlik bepul sinov bilan — yakuniy narx bozor testidan keyin belgilanadi.

| Imkoniyat | Free | Premium |
| --- | --- | --- |
| Faol uzoq muddatli maqsadlar | 3 ta | Cheksiz |
| Rejalashtirish (yil/chorak/oy/hafta/kun) | Bor | Bor |
| Odatlar | 5 ta | Cheksiz |
| Moliya hisoblari | 2 ta | Cheksiz |
| Byudjet va hisobotlar | Asosiy | Kengaytirilgan + eksport |
| AI murabbiy | 10 xabar / kun | 200 xabar / kun |
| AI dekompozitsiya | 3 / oy | Cheksiz (fair use) |
| AI haftalik sharh, moliyaviy tahlil, proaktiv xabarlar | Yo'q | Bor |
| Vizyon taxtasi rasmlari | 3 ta | Cheksiz |
| Streak muzlatish, vidjetlar, qo'shimcha mavzular | Yo'q | Bor |
| Bir nechta qurilmada sinxron | Bor | Bor |

**To'lov kanallari:**

- **Android ilova ichida — Google Play Billing.** Muqobil to'lov tizimi dasturi hozir faqat ayrim bozorlarda (EEA, Buyuk Britaniya, AQSh va boshqalar) ishlaydi, O'zbekiston bu ro'yxatda yo'q ([Google Play yordam](https://support.google.com/googleplay/android-developer/answer/17161464)). Xizmat haqi yillik daromadning birinchi $1M qismiga va avto-yangilanuvchi obunalarga 10% ([Android Developers Blog](https://android-developers.googleblog.com/2026/06/play-expanded-billing.html)).
- **Veb-sayt orqali — Click, Payme, Uzum.** Obuna saytda sotib olinadi va akkauntga bog'lanadi; ilova ichida tashqi to'lovga havola berish Play siyosatiga zid bo'lishi mumkin — huquqiy tekshiruvdan keyin.
- **iOS — App Store In-App Purchase** (2-bosqich).
- **Promo-kodlar** — hamkorlar, o'quv markazlari, korporativ mijozlar uchun.

Serverda yagona entitlement: obuna qaysi kanaldan kelmasin, `subscriptions` jadvalida bitta faol yozuv va bir xil imkoniyatlar.

## 17. Dizayn tizimi va UI

Dizayn yo'nalishi — "Ufq": iliq qog'oz fon, chuqur tungi-ko'k kartalar va "quyosh chiqishi" rangidagi urg'u. 11 ta mobil va 3 ta admin ekrani [UI dizayn kanvasida](https://claude.ai/artifact/AJveyGTLvsStytPrzrMQJR) chizilgan.

### 17.1. Ranglar (tokenlar)

| Token | Qiymat | Qayerda ishlatiladi |
| --- | --- | --- |
| paper | #F5F3EE | Ekran foni |
| card | #FFFFFF | Kartalar, maydonlar, pastki panel |
| ink | #14202B | Asosiy matn |
| ink-2 | #5A6573 | Ikkilamchi matn, izohlar |
| line | #E6E1D8 | Chegaralar, ajratgichlar |
| night | #12263A | Asosiy kartalar (kun fokusi, balans, missiya), asosiy tugma |
| sun | #E8643C | Urg'u: FAB, AI elementlari, faol tab, joriy nuqta |
| sun-dark | #B9461F | Oq fondagi urg'u matni (kontrast ≥ 4.5:1) |
| teal | #1F7A6B | Progress, daromad, bajarilgan holat |
| gold | #F2B33D | Streak, 80% byudjet ogohlantirishi |
| blue | #2F5BD3 | Ish/Karyera sohasi, II kvadrant |
| rose | #C8436A | Sevgi/Oila sohasi |
| red | #C23B3B | Limit oshdi, xavfli amallar |

### 17.2. Tipografiya va shakllar

- **Sarlavha va raqamlar:** Space Grotesk 600, 20–32 px; **matn:** Inter 400–600, 11–15 px. O'zbek lotinidagi ʻ belgisi uchun shriftlar fallback bilan tekshiriladi.
- **Burchaklar:** kartalar 18–24 px, tugmalar — to'liq yumaloq (pill), maydonlar 14 px.
- **Ikonlar:** chiziqli, 1.75 px qalinlik, 20–22 px; emoji ishlatilmaydi.
- **Bosish maydoni:** kamida 44 px; matn kontrasti kamida 4.5:1.
- **Pastki navigatsiya:** 5 ta tab (Bugun · Reja · Maqsadlar · Moliya · AI); tezkor qo'shish — "Bugun" ekranidagi FAB.

### 17.3. Ekranlar

| # | Ekran | Asosiy vazifa | TZ |
| --- | --- | --- | --- |
| 1 | Onboarding — hayot paneli | 4 ko'rsatkich bo'yicha boshlang'ich baho | FR-BOOK-01 |
| 2 | Onboarding — 80 yosh va missiya | Missiya bayonotini AI bilan yozish | FR-BOOK-15, AI-13 |
| 3 | Hayot xaritasi | Missiya, hayot g'ildiragi, 20 yillik vaqt chizig'i | FR-VIS-01–04 |
| 4 | Odisseya rejalari | 3 ta 5 yillik variant, 4 ta shkala, tanlash | FR-BOOK-04, AI-14 |
| 5 | Maqsad daraxti | Kaskad, progress, bog'langan jamg'arma va odat | FR-GOAL-01–07 |
| 6 | Bugun | Kun fokusi, odatlar, kunlik byudjet, AI maslahati | FR-TODAY-01–07 |
| 7 | Haftalik reja | Rollar bo'yicha katta toshlar, II kvadrant ulushi | FR-BOOK-16, 18 |
| 8 | Odat ustasi | Shaxsiyat, signal, zanjir, 2 daqiqalik versiya | FR-BOOK-08–10, AI-16 |
| 9 | Haftalik sharh | Energiya, xatolar, ta'sir doirasi, arrani charxlash | FR-BOOK-03, 07, 14, 17 |
| 10 | Moliya | Balans, tabiiy tilda kiritish, byudjet, jamg'arma | FR-FIN-01–11 |
| 11 | AI murabbiy | Chat, maqsad daraxti taklifi va tasdiqlash | AI-01, AI-03 |
| A1 | Admin · Dashboard | KPI, DAU, funnel, retention, AI so'rovlar | 7-bo'lim |
| A2 | Admin · Foydalanuvchilar | Qidiruv, filtr, meta-ma'lumot, amallar | 7-bo'lim |
| A3 | Admin · AI boshqaruvi | Byudjet, xarajat, promptlar, routing, limitlar | 6.3, 6.4 |

Compose Multiplatform'da bu tokenlar Material 3 `ColorScheme` va `Typography` ustidan o'z temasi sifatida beriladi; qorong'i mavzu juftliklari 0-bosqichda tayyorlanadi.

## 18. Ishlab chiqish bosqichlari

Android v1.0 loyiha boshlanganidan taxminan 21 hafta (≈5 oy) keyin chiqadi; v1.1 va iOS keyingi 8 haftada parallel ishlanadi.

&#91;embedded content: Bosqichlar xaritasi · 7 bosqich, 5 gate\]

Har bir bosqich faqat gate sharti bajarilganda yopiladi; ish 2 haftalik sprintlarda olib boriladi.

### 18.1. Jamoa (taxminiy)

| Rol | Soni | Bandlik |
| --- | --- | --- |
| Mahsulot menejeri / biznes-tahlilchi | 1 | To'liq |
| UI/UX dizayner | 1 | 0-bosqichda to'liq, keyin 50% |
| KMP (Kotlin) dasturchi | 2 | To'liq; 5-bosqichda biri iOS'ga o'tadi |
| Backend (Java/Spring) dasturchi | 2 | To'liq |
| Frontend (Angular) dasturchi | 1 | 1-bosqichdan, 50–100% |
| QA muhandis | 1 | 1-bosqichdan to'liq |
| DevOps | 1 | 50% |
| AI muhandis (promptlar, baholash) | 1 | 50% |

Muddatlar shu jamoa tarkibiga asoslangan taxmin; kichikroq jamoada (masalan, 1 KMP + 1 backend dasturchi) ular taxminan 1,7–2 barobar uzayadi.

## 19. Test strategiyasi va qabul qilish mezonlari

Har bir PR CI'da unit, integratsiya va arxitektura testlaridan o'tadi; relizdan oldin E2E, yuklama, AI golden set va xavfsizlik testlari bajariladi.

| Daraja | Vosita | Nima tekshiriladi |
| --- | --- | --- |
| Unit (mobil) | kotlin.test, Turbine (commonTest) | Use case'lar, progress, byudjet, streak, sinxron mantiqi |
| Unit (backend) | JUnit 5, AssertJ | Servislar, domen qoidalari |
| Integratsiya | Testcontainers 2.x (PostgreSQL, Redis, MinIO) | Repository, migratsiyalar, sinxron push/pull |
| Arxitektura | ArchUnit, Spring Modulith verify | Modul chegaralari buzilmaganligi |
| Kontrakt | OpenAPI sxemasi + klient generatsiyasi | Mobil va backend mosligi |
| UI | Compose UI test, skrinshot testlar | Asosiy ekranlar, 3 til, yorug'/qorong'i mavzu |
| E2E | Maestro | Onboarding, maqsad yaratish, offline → sinxron, xarid |
| AI | Golden set (300 so'rov) | JSON validligi, til sifati, xavfsizlik chegaralari |
| Yuklama | k6 yoki Gatling | 5 000 bir vaqtdagi foydalanuvchi, p95 < 300 ms |
| Xavfsizlik | OWASP ZAP, MobSF | OWASP Top 10, MASVS |

### 19.1. MVP qabul qilish mezonlari

- [ ] Yangi foydalanuvchi 5 daqiqa ichida onboardingni tugatib, vizyon qoralamasi, 1 ta maqsad va birinchi haftalik rejani oladi.
- [ ] "20 yillik" maqsad AI orqali kamida 4 darajaga bo'linadi va faqat foydalanuvchi tasdiqlagandan keyin saqlanadi.
- [ ] Maqsad progressi bola maqsadlar va vazifalar bajarilganda avtomatik yangilanadi.
- [ ] Internetsiz vazifa, odat va tranzaksiya qo'shiladi; internet qaytgach 30 s ichida serverga sinxronlanadi.
- [ ] Ikki qurilmada bir vaqtda tahrirlashda ma'lumot yo'qolmaydi (konflikt qoidalari 11.3 bo'yicha).
- [ ] Xarajat 3 bosishda yoki bitta tabiiy til jumlasida ("taksi 25 ming") kiritiladi.
- [ ] Byudjet 80% ga yetganda bildirishnoma keladi; "Bugun" ekrani kunlik qoldiqni ko'rsatadi.
- [ ] Free AI limiti tugaganda tushunarli xabar, yangilanish vaqti va Premium taklifi ko'rsatiladi.
- [ ] Barcha ekranlar o'zbek, rus, ingliz tillarida to'liq tarjima qilingan.
- [ ] Akkauntni o'chirish ilova ichidan va veb sahifadan ishlaydi.
- [ ] Admin paneldan bloklash, Premium berish, prompt versiyasini almashtirish ishlaydi va har biri audit logga yoziladi.
- [ ] Yopiq betada crash-free sessiyalar ≥ 99.5%.

## 20. Xavflar va ularni kamaytirish

Eng katta xavflar — foydalanuvchilarning 2–3 haftadan keyin ilovani tashlab ketishi va AI'ning o'zbek tilidagi sifati; ikkalasi ham 0-bosqichda prototip va PoC bilan tekshiriladi.

| Xavf | Ehtimol | Ta'sir | Kamaytirish |
| --- | --- | --- | --- |
| Retention past (ilova 2–3 haftada tashlanadi) | Yuqori | Yuqori | Haftalik rejalash marosimi, streak, proaktiv AI xabarlar, sodda "Bugun" ekrani, 5 daqiqalik onboarding |
| AI o'zbek tilida sifatsiz | O'rta | Yuqori | 0-bosqichda 2–3 modelni golden set bilan solishtirish, o'zbekcha atamalar lug'ati, tasdiqlash oqimi |
| AI xarajatlari oshib ketadi | O'rta | Yuqori | Tarif limitlari, model routing, kesh, prompt caching, oylik byudjet alertlari |
| Funksiyalar haddan tashqari ko'p (MVP cho'ziladi) | Yuqori | O'rta | MVP doirasini qat'iy ushlash; v1.1/v2 ga ko'chirish; 2 haftalik sprintlar |
| Sinxron konfliktlari, ma'lumot yo'qolishi | O'rta | Yuqori | Outbox, idempotent push, soft delete, serverda qayta hisoblash, integratsiya testlari |
| Shaxsiy ma'lumotlar va xorijga uzatish talablari | O'rta | Yuqori | Yurist xulosasi, lokal hosting, alohida rozilik, maskalash |
| To'lov siyosati (Play Billing) | O'rta | O'rta | Ilova ichida faqat Play Billing; veb to'lov huquqiy tekshiruvdan keyin |
| KMP/CMP kutubxonalarida beta komponentlar | Past | O'rta | Faqat barqaror versiyalar; beta API'lar uchun o'z o'ramlari (wrapper) |
| SMS OTP suiiste'moli (SMS-pumping) | O'rta | O'rta | Play Integrity, IP va raqam limitlari, Google login'ni birinchi o'ringa qo'yish |

## 21. Manbalar

- [What's new in Kotlin 2.4.20](https://kotlinlang.org/docs/whatsnew2420.html) va [Kotlin 2.4.0 Released](https://blog.jetbrains.com/kotlin/2026/06/kotlin-2-4-0-released/)
- [What's new in Compose Multiplatform 1.12.2](https://kotlinlang.org/docs/multiplatform/whats-new-compose-112.html), [1.13.0-beta01](https://kotlinlang.org/docs/multiplatform/whats-new-compose-113.html)
- [Jetpack Compose November '26 release](https://developer.android.com/blog/posts/jetpack-compose-november-2026-release)
- [Navigation 3 releases](https://developer.android.com/jetpack/androidx/releases/navigation3)
- [Room 3 releases](https://developer.android.com/jetpack/androidx/releases/room3)
- [Ktor 3.6.0 is now available](https://blog.jetbrains.com/ktor/2026/09/18/ktor-3-6-0-is-now-available/)
- [Koin releases](https://insert-koin.io/docs/support/releases)
- [Android Gradle plugin release notes](https://developer.android.com/build/releases/gradle-plugin)
- [Google Play target API level requirements](https://developer.android.com/google/play/requirements/target-sdk)
- [Spring Boot 4.2 version status](https://endoflife.ai/spring-boot/4.2), [Spring Boot 4.1 (InfoQ)](https://infoq.com/news/2026/06/spring-boot-4-1)
- [Spring AI 2.0.0 GA](https://spring.io/blog/2026/06/12/spring-ai-2-0-0-GA-available-now/), [Spring AI 2.1.0-RC1](https://letsdatascience.com/news/spring-ai-210-rc1-adds-session-memory-and-tool-confirmation-253f5890)
- [The arrival of Java 27](https://blogs.oracle.com/java/post/the-arrival-of-java-27)
- [PostgreSQL 18.7 release notes](https://www.postgresql.org/docs/18/release-18-7.html)
- [What's new in Angular 22.1](https://blog.ninja-squad.com/2026/07/29/what-is-new-angular-22.1)
- [Uzbekistan approves 49 countries for simplified personal data transfers (kun.uz)](https://kun.uz/en/news/2026/08/04/uzbekistan-approves-49-countries-for-simplified-personal-data-transfers)
- [Amendments to the Law "On Personal Data" (Legal500)](https://www.legal500.com/developments/thought-leadership/legislative-updates-in-the-field-of-artificial-intelligence-and-personal-data-regulation-uzbekistan/)
- [Google Play: billing choice markets](https://support.google.com/googleplay/android-developer/answer/17161464), [Expanded billing choice and lower fees](https://android-developers.googleblog.com/2026/06/play-expanded-billing.html)

Metodologiya manbalari (kitoblar): Bill Burnett, Dave Evans — "Designing Your Life" (2016); James Clear — "Atomic Habits" (2018); Stephen R. Covey — "The 7 Habits of Highly Effective People" (1989). 3.3-bo'limda ularning g'oyalari o'z so'zlarimiz bilan qisqacha berilgan, kitob matnidan iqtibos olinmagan.

## 22. Amalga oshirish jurnali va texnik o'zgarishlar (2026-11-23)

Loyiha bitta monorepoda (`backend/`, `mobile/`, `admin/`, `infra/`, `.github/workflows/ci.yml`) yaratildi va lokal muhitda ishga tushirildi. Ishlab chiqish jarayonida TZ v1.0 ga nisbatan kiritilgan aniq texnik o'zgarishlar quyidagilar:

### 22.1. Backend (`backend/`)

- **Ochiq umumiy yadro (`shared`):** Spring Modulith 2.0.1 chegaralari buzilmasligi uchun `uz.mylive.planner.shared` paketi `@ApplicationModule(type = Type.OPEN)` deb belgilandi (`UuidV7`, `Money`, `BaseEntity`, `ApiException`, `GlobalExceptionHandler`, `SecurityConfig`, `CurrentUser`, `AesGcmEncryptor`, `PiiMasker`).
- **Jackson 3 moslashuvi:** Spring Boot 4.2 tarkibidagi Jackson 3 sukut bo'yicha `null` qiymatlarni primitiv `boolean`/`int` maydonlarga o'tkazishni taqiqlaydi (`FAIL_ON_NULL_FOR_PRIMITIVES`); shu sabab ixtiyoriy DTO maydonlari (`TaskInput`, `HabitLogRequest` va h.k.) boxed tiplarga (`Boolean`, `Integer`) o'tkazildi.
- **Ma'lumotlar bazasi sxemasi va Flyway (`V1`–`V7`):**
  - Hibernate 7 `ddl-auto: validate` tekshiruvi bilan moslik uchun `CHAR(3)` / `CHAR(4)` / `CHAR(7)` ustunlari (`currency`, `base_currency`, `last4`, `period_month`) `VARCHAR(3)` / `VARCHAR(4)` / `VARCHAR(7)` ga o'zgartirildi (`V2`, `V4`, `V5`).
  - `goal_checkins.value` ustuni H2 `MODE=PostgreSQL` testlarida SQL kalit so'zi (`value`) bilan to'qnashmasligi uchun `checkin_value` deb nomlandi (`V3`).
  - Foydalanuvchi hayot rollari jadvali admin RBAC rollaridan farqlash uchun `user_roles`, analitika jadvali esa `analytics_events` deb nomlandi (`V2`, `V5`).
  - Spring Modulith JPA event registry uchun [V6__event_publication.sql](file:///Users/kuranbay/Projects/Live-Planner-V3/backend/src/main/resources/db/migration/V6__event_publication.sql) va `support_tickets` ni `BaseEntity` bilan moslash uchun [V7__support_tickets_base_columns.sql](file:///Users/kuranbay/Projects/Live-Planner-V3/backend/src/main/resources/db/migration/V7__support_tickets_base_columns.sql) qo'shildi.
- **Qo'shimcha REST endpointlar va bootstrap:**
  - `POST /api/v1/auth/guest` (mehmon sessiyasi), `POST /api/v1/ai/chat/stream` (SSE), `POST /api/v1/ai/messages/{id}/feedback`, `GET/POST /api/v1/goals/{id}/milestones`, `POST /api/v1/milestones/{id}/complete`, `POST /api/v1/savings-goals/{id}/contribute`, `POST /api/v1/debts/{id}/pay`.
  - Admin API'ga `POST /api/admin/v1/auth/login`, `PATCH /api/admin/v1/tickets/{id}`, `GET /api/admin/v1/subscriptions` qo'shildi; [AdminBootstrap.java](file:///Users/kuranbay/Projects/Live-Planner-V3/backend/src/main/java/uz/mylive/planner/admin/application/AdminBootstrap.java) bo'sh bazada `ADMIN_BOOTSTRAP_EMAIL`/`ADMIN_BOOTSTRAP_PASSWORD` muhit o'zgaruvchilaridan Super Admin hisobini va 3 ta boshlang'ich feature flag'ni yaratadi.
  - `ANTHROPIC_API_KEY` berilmagan lokal muhitda (`disabled-dev-key`) `AiCoachService` deterministik fallback javoblar bilan ishlaydi; haqiqiy kalit bilan [CoachToolBox.java](file:///Users/kuranbay/Projects/Live-Planner-V3/backend/src/main/java/uz/mylive/planner/ai/application/CoachToolBox.java) (`@Tool`) ulanadi.

### 22.2. Mobil ilova (`mobile/`)

- **Modullar va UI:** Onboarding [AuthFeature.kt](file:///Users/kuranbay/Projects/Live-Planner-V3/mobile/feature/auth/src/commonMain/kotlin/uz/mylive/planner/feature/auth/AuthFeature.kt) ichida, Hayot xaritasi (8 soha) [GoalsFeature.kt](file:///Users/kuranbay/Projects/Live-Planner-V3/mobile/feature/goals/src/commonMain/kotlin/uz/mylive/planner/feature/goals/GoalsFeature.kt) ichida, Profil va sozlamalar (qorong'i mavzu, AI moliya roziligi) [LivePlannerRootApp.kt](file:///Users/kuranbay/Projects/Live-Planner-V3/mobile/composeApp/src/commonMain/kotlin/uz/mylive/planner/LivePlannerRootApp.kt) da, Byudjet va Jamg'arma ko'rinishi [FinanceFeature.kt](file:///Users/kuranbay/Projects/Live-Planner-V3/mobile/feature/finance/src/commonMain/kotlin/uz/mylive/planner/feature/finance/FinanceFeature.kt) da, Haftalik sharh esa [PlannerFeature.kt](file:///Users/kuranbay/Projects/Live-Planner-V3/mobile/feature/planner/src/commonMain/kotlin/uz/mylive/planner/feature/planner/PlannerFeature.kt) da amalga oshirildi.
- **Lokal baza:** `Room 3` (`3.0.3`, `androidx.room3` paketi) va `sqlite-bundled:2.7.1` bilan ishga tushirildi; SQLCipher shifrlash, Android Keystore token saqlash, WorkManager va DataStore keyingi sprintda qo'shiladi.
- **Android ishga tushirish:** `androidApp-debug.apk` (`20 MB`) yig'ilib `Medium_Phone_API_37.0` emulyatorida o'rnatildi va ishga tushirildi.

### 22.3. Admin panel (`admin/`)

- Angular `22.3.0` + `ngx-echarts` `22.0.0` (`echarts: () => import('echarts')` lazy import) + lazy-loaded route'lar bilan initial bundle hajmi `330.98 kB` da saqlandi.
- `proxy.conf.json` orqali `/api/*` so'rovlar `http://localhost:8080` ga yo'naltirildi; JWT token `localStorage` (`mlp_admin_token`) orqali [admin-auth.interceptor.ts](file:///Users/kuranbay/Projects/Live-Planner-V3/admin/src/app/core/admin-auth.interceptor.ts) bilan yuboriladi. Backendga ulanilmaganda offline preview ma'lumotlari ko'rsatiladi.

### 22.4. Infratuzilma, CI/CD va joriy tekshiruv natijalari

- **Docker Compose ([docker-compose.yml](file:///Users/kuranbay/Projects/Live-Planner-V3/infra/docker-compose.yml)):**
  - `pgvector/pgvector:pg18` lokal `5432` porti bilan to'qnashmasligi uchun `${POSTGRES_PORT:-5433}:5432` portiga bog'landi va PostgreSQL 18 talabi bo'yicha `/var/lib/postgresql` ga mount qilindi.
  - `valkey/valkey:8-alpine` (`6379`) ishga tushirildi.
  - `minio/minio` Docker Hub pull cheklovi sabab `storage` profiliga o'tkazildi; `prometheus` (`observability`/`full` profili) hamda `backend` va `admin` servislari (`full` profili) qo'shildi.
- **Docker va CI:** [backend/Dockerfile](file:///Users/kuranbay/Projects/Live-Planner-V3/backend/Dockerfile), [admin/Dockerfile](file:///Users/kuranbay/Projects/Live-Planner-V3/admin/Dockerfile), [nginx.conf](file:///Users/kuranbay/Projects/Live-Planner-V3/admin/nginx.conf), [ci.yml](file:///Users/kuranbay/Projects/Live-Planner-V3/.github/workflows/ci.yml) yaratildi.
- **Oxirgi tekshiruvlar:**
  - Backend: `./gradlew test --no-daemon` (`8/8` test: `ModularArchitectureTest` 2, `DomainLogicUnitTests` 5, `EndToEndApiTest` 1) + PostgreSQL 18 bilan `bootRun` (`:8080`, `/actuator/health` `UP`).
  - Mobile: `./gradlew jvmTest :androidApp:assembleDebug --no-daemon` (`4/4` `jvmTest` test, APK `Medium_Phone_API_37.0` emulyatorida ishga tushirildi).
  - Admin: `npm run build` + `ng test --watch=false` (`3/3` Vitest test) + `ng serve --port 4200`.
