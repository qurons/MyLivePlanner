package uz.mylive.planner.core.designsystem.i18n

private fun uzStatus(s: String) = when (s) {
    "TODO" -> "Rejada"; "IN_PROGRESS" -> "Jarayonda"; "DONE" -> "Bajarildi"; "CANCELLED" -> "Bekor qilingan"; else -> s
}

private fun ruStatus(s: String) = when (s) {
    "TODO" -> "Запланировано"; "IN_PROGRESS" -> "В работе"; "DONE" -> "Выполнено"; "CANCELLED" -> "Отменено"; else -> s
}

private fun enStatus(s: String) = when (s) {
    "TODO" -> "To do"; "IN_PROGRESS" -> "In progress"; "DONE" -> "Done"; "CANCELLED" -> "Cancelled"; else -> s
}

private fun uzSyncReason(code: String) = when (code) {
    "INVALID_FIELD" -> "maʼlumot notoʻgʻri"
    "NOT_OWNED" -> "bu yozuv sizga tegishli emas"
    "DOMAIN_RULE" -> "qoidaga mos kelmadi"
    "IMMUTABLE_ENTRY" -> "saqlangan yozuvni oʻzgartirib boʻlmaydi"
    "MISSING_REFERENCE" -> "bogʻlangan yozuv topilmadi"
    else -> "server qabul qilmadi"
}

private fun ruSyncReason(code: String) = when (code) {
    "INVALID_FIELD" -> "неверные данные"
    "NOT_OWNED" -> "запись принадлежит другому пользователю"
    "DOMAIN_RULE" -> "нарушено правило"
    "IMMUTABLE_ENTRY" -> "сохранённую запись нельзя изменить"
    "MISSING_REFERENCE" -> "связанная запись не найдена"
    else -> "сервер не принял изменение"
}

private fun enSyncReason(code: String) = when (code) {
    "INVALID_FIELD" -> "invalid data"
    "NOT_OWNED" -> "belongs to another account"
    "DOMAIN_RULE" -> "breaks a rule"
    "IMMUTABLE_ENTRY" -> "saved entries can't be edited"
    "MISSING_REFERENCE" -> "linked item not found"
    else -> "not accepted by the server"
}

private fun uzSyncEntity(code: String) = when (code) {
    "task" -> "Vazifa"; "habit" -> "Odat"; "goal" -> "Maqsad"; "account" -> "Hisob"; "transaction" -> "Tranzaksiya"
    else -> code
}

private fun ruSyncEntity(code: String) = when (code) {
    "task" -> "Задача"; "habit" -> "Привычка"; "goal" -> "Цель"; "account" -> "Счёт"; "transaction" -> "Операция"
    else -> code
}

private fun enSyncEntity(code: String) = when (code) {
    "task" -> "Task"; "habit" -> "Habit"; "goal" -> "Goal"; "account" -> "Account"; "transaction" -> "Transaction"
    else -> code
}

val UzStrings = AppStrings(
    language = AppLanguage.UZ,
    tabToday = "Bugun", tabPlanner = "Reja", tabGoals = "Maqsadlar", tabFinance = "Moliya", tabAi = "AI",
    settingsTitle = "Profil va sozlamalar", darkTheme = "Qorongʻi mavzu", aiFinanceConsent = "AI ga moliya roziligi",
    languageLabel = "Til",
    calendarTitle = "Kalendar", calendarHint = "Sanasi bor vazifalar Google yoki telefon kalendaringizda koʻrinadi. Havolani hech kimga bermang.",
    calendarCreate = "Kalendarga qoʻshish", calendarOpen = "Kalendarda ochish", calendarOff = "Oʻchirish",
    calendarError = "Havolani olib boʻlmadi. Internetni tekshiring.", close = "Yopish", save = "Saqlash", cancel = "Bekor",
    aiTitle = "AI murabbiy",
    aiGreeting = "Assalomu alaykum! Katta maqsadingizni yozing — men uni bosqichlarga va haftalik vazifalarga boʻlib beraman.",
    aiDraftFallback = { "\"$it\" maqsadingiz uchun 3 bosqichli reja qoralamasi tayyorladim. Tasdiqlasangiz maqsadlar daraxtiga qoʻshaman." },
    aiQuotaLeft = { left, limit -> "Bugun $left/$limit ta AI soʻrov qoldi" },
    aiLimitReached = { "AI soʻrov limiti tugadi. $it dan keyin yana foydalanishingiz mumkin. Reja va vazifalarni hozir ham qoʻlda qoʻshsangiz boʻladi." },
    aiYearlyStep = { "$it — 1-yillik bosqich" },
    aiWeekTask = { "$it: birinchi 45 daqiqalik qadam" },
    aiAccepted = "Taklif qabul qilindi va maqsad hamda haftalik vazifa saqlandi!",
    aiPendingBadge = "AI taklifi · Tasdiqlash kutilmoqda",
    aiYearlyGoal = { "Yillik maqsad: $it" }, aiFirstWeekTask = { "1-hafta vazifasi: $it" },
    accept = "Qabul qilish", reject = "Rad etish", aiInputHint = "Maqsad yoki savol yozing...", send = "Yuborish",
    tagline = "5 daqiqada vizyon, birinchi maqsad va haftalik reja",
    onboardingStep0 = "Hayotingizni 7 darajada rejalashtiring", onboardingStep1 = "Hayot paneli (4 asosiy koʻrsatkich)",
    onboardingStep2 = "80 yoshdagi tavalludingiz va missiya",
    signInTitle = "Hisobingizga kiring", signingIn = "Kirilmoqda...", signInGoogle = "Google bilan kirish",
    tryAsGuest = "Mehmon sifatida sinab koʻrish",
    googleUnavailable = "Google bilan kirish bu qurilmada hali mavjud emas",
    googleFailed = "Google bilan kirib boʻlmadi. Qayta urinib koʻring.",
    serverUnreachable = "Serverga ulanib boʻlmadi",
    rateLife = "Hozirgi hayotingizni baholang (0–100%)",
    areaHealth = "Salomatlik", areaWork = "Ish va karyera", areaPlay = "Zavq va dam olish", areaLove = "Sevgi va oila",
    continueLabel = "Davom etish", missionTitle = "Shaxsiy missiya bayonoti",
    missionPrompt = "Yaqinlaringiz siz haqingizda nima deyishini xohlaysiz? 2–3 jumlada yozing.",
    missionLabel = "Mening missiyam", startPlanning = "Rejalashtirishni boshlash",
    financeTitle = "Moliya", transactionsTab = "Tranzaksiyalar", budgetTab = "Byudjet va Jamgʻarma",
    totalBalance = "Umumiy balans", monthExpense = { "Oylik xarajat: $it" },
    quickEntry = "Tezkor tabiiy tilda kiritish", quickEntryHint = "Masalan: tushlik 45 ming", add = "Kiritish",
    recentTransactions = "Soʻnggi tranzaksiyalar", monthlyBudgets = "Oylik byudjetlar", savingsGoals = "Jamgʻarma maqsadlari",
    perMonthNeeded = { "Oyiga kerak: $it" }, cashAccount = "Naqd",
    noBudgets = "Bu oy uchun byudjet belgilanmagan", noSavingsGoals = "Hali jamgʻarma maqsadi yoʻq",
    goalsTitle = "Maqsadlar", addGoal = "+ Maqsad", treeTab = "Daraxt", lifeMapTab = "Hayot xaritasi", odysseyTab = "Odisseya",
    newGoal = "Yangi maqsad", goalName = "Maqsad nomi", goalWhy = "Nima uchun?",
    noLifeAreas = "Hayot sohalari hali belgilanmagan", noVisionYet = "Bu soha uchun hali vizyon yozilmagan",
    noOdyssey = "Hali Odisseya rejalari yoʻq. AI murabbiydan 3 variant soʻrang.",
    odysseyVariant = { "$it-variant" },
    odysseyScores = { r, l, c, h -> "Resurs: $r% · Yoqimlilik: $l% · Ishonch: $c% · Uygʻunlik: $h%" },
    chosen = "Tanlangan",
    habitBuilderTitle = "Odat ustasi (4 qonun)", habitName = "Odat nomi", habitIdentity = "Men ... odamman",
    habitMinimal = "2 daqiqalik versiya", createHabit = "Odat yaratish",
    plannerTitle = "Rejalashtirish", weeklyPlan = "Haftalik reja", weeklyReview = "Haftalik sharh",
    q2Label = "II kvadrant (muhim, shoshilinch emas)", q2Share = { "$it% vaqt ulushi" }, bigRock = "Katta tosh",
    taskMeta = { min, status -> "$min daq · Holat: ${uzStatus(status)}" }, taskStatus = ::uzStatus,
    lessonsTitle = "Xatolar va saboqlar", lessonLabel = "Bu haftadan olgan asosiy sabogʻim",
    influenceLabel = "Taʼsir doiram: keyingi hafta oʻzgartiradigan 1 qadam",
    sharpenSaw = "Arrani charxlash (4 yoʻnalishli yangilanish)",
    renewPhysical = "Jismoniy (sport, uyqu, ovqat)", renewMental = "Aqliy (kitob, oʻrganish, reja)",
    renewSocial = "Ijtimoiy-hissiy (oila, yaqinlar)", renewSpiritual = "Maʼnaviy (qadriyat, shukronalik)",
    reviewSaved = "Sharh saqlandi ✓", saveReview = "Haftalik sharhni saqlash",
    synced = "Sinxronlandi", syncPending = { "Kutilmoqda ($it)" }, syncing = "Sinxronlanmoqda...", offline = "Oflayn",
    todayTitle = "Bugun", todaySubtitle = "Kun fokusi va tezkor ijro", mitTitle = "Kun fokusi (MIT)",
    mitEmpty = "Bugun uchun muhim vazifa qoʻshing (+ tugmasi)",
    minutesQuadrant = { min, q -> "$min daq · $q" }, todayHabits = "Bugungi odatlar", addHabit = "+ Odat",
    noHabits = "Hali odatlar qoʻshilmagan", twoMinuteVersion = { "2 daq: $it" }, streakDays = { "$it kun" },
    activeGoals = "Faol maqsadlar", todayMoney = "Bugungi moliya", todaySpent = "Bugungi xarajat",
    todayAllowed = "Bugun ruxsat etilgan",
    approxInBase = { "≈ $it (Markaziy bank kursi boʻyicha)" }, noFinanceYet = "Hali moliyaviy yozuv yoʻq",
    noBudgetSet = "Byudjet belgilanmagan", q2NoTasksThisWeek = "Bu haftaga rejalashtirilgan vazifa yoʻq",
    weekOf = { "Hafta: $it" }, coachTipTitle = "AI murabbiy maslahati",
    coachTipDefault = "Bugun Q2 (muhim, shoshilinch emas) 1 ta katta toshni soat 09:00 da yakunlang.",
    quickAddTask = "Tezkor vazifa qoʻshish", taskName = "Vazifa nomi",
    syncBadgeSignIn = "Kirish kerak", syncBadgeAttention = "Eʼtibor bering",
    syncDiagnosticsTitle = "Sinxronlash holati",
    syncStateUpToDate = "Hammasi sinxronlangan",
    syncStateWaiting = { "$it ta oʻzgarish yuborilishini kutmoqda" },
    syncStateSyncing = "Sinxronlanmoqda...",
    syncStateOffline = "Internet yoʻq. Ulanish tiklanganda avtomatik qayta urinamiz.",
    syncStateSignIn = "Sessiya tugadi. Qayta kiring.",
    syncStateServer = "Serverda muammo. Birozdan keyin qayta urinib koʻring.",
    syncStateRejected = { "$it ta oʻzgarish qabul qilinmadi. Qayta yuboring yoki bekor qiling." },
    syncLastSynced = { "Oxirgi sinxronlash: $it" }, syncNeverSynced = "Hali sinxronlanmagan",
    syncFailedAttempts = { "Muvaffaqiyatsiz urinishlar: $it" },
    syncRejectedItem = { entity, reason -> "$entity: $reason" },
    syncReasonLabel = ::uzSyncReason, syncEntityLabel = ::uzSyncEntity,
    syncRetryNow = "Hozir qayta urinish", syncDismiss = "Hammasini bekor qilish", syncClose = "Yopish",
    localDataWipeFailed = "Bu qurilmadagi oldingi akkaunt maʼlumotlarini oʻchirib boʻlmadi. Maʼlumotlar aralashib ketmasligi uchun ilova hozircha yopiq.",
    signOut = "Akkauntdan chiqish",
    syncRetryChange = "Qayta yuborish", syncDiscardChange = "Bekor qilish",
)

val RuStrings = AppStrings(
    language = AppLanguage.RU,
    tabToday = "Сегодня", tabPlanner = "План", tabGoals = "Цели", tabFinance = "Финансы", tabAi = "AI",
    settingsTitle = "Профиль и настройки", darkTheme = "Тёмная тема", aiFinanceConsent = "Разрешить AI видеть мои финансы",
    languageLabel = "Язык",
    calendarTitle = "Календарь", calendarHint = "Задачи с датой появятся в Google или в календаре телефона. Никому не передавайте ссылку.",
    calendarCreate = "Добавить в календарь", calendarOpen = "Открыть в календаре", calendarOff = "Отключить",
    calendarError = "Не удалось получить ссылку. Проверьте интернет.", close = "Закрыть", save = "Сохранить", cancel = "Отмена",
    aiTitle = "AI-коуч",
    aiGreeting = "Здравствуйте! Напишите свою большую цель — я разобью её на этапы и задачи на неделю.",
    aiDraftFallback = { "Я подготовил черновик плана из 3 этапов для цели «$it». Подтвердите, и я добавлю его в дерево целей." },
    aiQuotaLeft = { left, limit -> "Сегодня осталось $left из $limit запросов к ИИ" },
    aiLimitReached = { "Лимит запросов к ИИ исчерпан. Снова можно будет после $it. Цели и задачи можно добавить вручную уже сейчас." },
    aiYearlyStep = { "$it — этап на первый год" },
    aiWeekTask = { "$it: первый шаг на 45 минут" },
    aiAccepted = "Предложение принято: цель и задача на неделю сохранены!",
    aiPendingBadge = "Предложение AI · ждёт подтверждения",
    aiYearlyGoal = { "Цель на год: $it" }, aiFirstWeekTask = { "Задача на 1-ю неделю: $it" },
    accept = "Принять", reject = "Отклонить", aiInputHint = "Напишите цель или вопрос...", send = "Отправить",
    tagline = "Видение, первая цель и план на неделю за 5 минут",
    onboardingStep0 = "Планируйте жизнь на 7 уровнях", onboardingStep1 = "Панель жизни (4 главных показателя)",
    onboardingStep2 = "Ваш 80-летний юбилей и миссия",
    signInTitle = "Войдите в аккаунт", signingIn = "Вход...", signInGoogle = "Войти через Google",
    tryAsGuest = "Попробовать без регистрации",
    googleUnavailable = "Вход через Google пока недоступен на этом устройстве",
    googleFailed = "Не удалось войти через Google. Попробуйте ещё раз.",
    serverUnreachable = "Не удалось подключиться к серверу",
    rateLife = "Оцените свою жизнь сейчас (0–100%)",
    areaHealth = "Здоровье", areaWork = "Работа и карьера", areaPlay = "Отдых и удовольствие", areaLove = "Любовь и семья",
    continueLabel = "Продолжить", missionTitle = "Личная миссия",
    missionPrompt = "Что бы вы хотели, чтобы о вас говорили близкие? Напишите 2–3 предложения.",
    missionLabel = "Моя миссия", startPlanning = "Начать планировать",
    financeTitle = "Финансы", transactionsTab = "Операции", budgetTab = "Бюджет и накопления",
    totalBalance = "Общий баланс", monthExpense = { "Расходы за месяц: $it" },
    quickEntry = "Быстрый ввод обычным текстом", quickEntryHint = "Например: обед 450", add = "Добавить",
    recentTransactions = "Последние операции", monthlyBudgets = "Бюджеты на месяц", savingsGoals = "Цели накоплений",
    perMonthNeeded = { "Нужно в месяц: $it" }, cashAccount = "Наличные",
    noBudgets = "Бюджет на этот месяц не задан", noSavingsGoals = "Целей накоплений пока нет",
    goalsTitle = "Цели", addGoal = "+ Цель", treeTab = "Дерево", lifeMapTab = "Карта жизни", odysseyTab = "Одиссея",
    newGoal = "Новая цель", goalName = "Название цели", goalWhy = "Зачем?",
    noLifeAreas = "Сферы жизни ещё не заданы", noVisionYet = "Для этой сферы ещё нет видения",
    noOdyssey = "Планов «Одиссея» пока нет. Попросите AI-коуча предложить 3 варианта.",
    odysseyVariant = { "Вариант $it" },
    odysseyScores = { r, l, c, h -> "Ресурсы: $r% · Нравится: $l% · Уверенность: $c% · Согласованность: $h%" },
    chosen = "Выбран",
    habitBuilderTitle = "Конструктор привычек (4 закона)", habitName = "Название привычки",
    habitIdentity = "Я — человек, который ...", habitMinimal = "Версия на 2 минуты", createHabit = "Создать привычку",
    plannerTitle = "Планирование", weeklyPlan = "План на неделю", weeklyReview = "Обзор недели",
    q2Label = "II квадрант (важно, не срочно)", q2Share = { "$it% времени" }, bigRock = "Большой камень",
    taskMeta = { min, status -> "$min мин · Статус: ${ruStatus(status)}" }, taskStatus = ::ruStatus,
    lessonsTitle = "Ошибки и уроки", lessonLabel = "Главный урок этой недели",
    influenceLabel = "Круг влияния: 1 шаг, который я изменю на следующей неделе",
    sharpenSaw = "Заточка пилы (обновление в 4 сферах)",
    renewPhysical = "Физическое (спорт, сон, питание)", renewMental = "Умственное (книги, учёба, план)",
    renewSocial = "Социально-эмоциональное (семья, близкие)", renewSpiritual = "Духовное (ценности, благодарность)",
    reviewSaved = "Обзор сохранён ✓", saveReview = "Сохранить обзор недели",
    synced = "Синхронизировано", syncPending = { "Ожидает ($it)" }, syncing = "Синхронизация...", offline = "Офлайн",
    todayTitle = "Сегодня", todaySubtitle = "Фокус дня и быстрые действия", mitTitle = "Фокус дня (MIT)",
    mitEmpty = "Добавьте важную задачу на сегодня (кнопка +)",
    minutesQuadrant = { min, q -> "$min мин · $q" }, todayHabits = "Привычки на сегодня", addHabit = "+ Привычка",
    noHabits = "Привычек пока нет", twoMinuteVersion = { "2 мин: $it" },
    streakDays = { "$it ${ruPlural(it, "день", "дня", "дней")}" },
    activeGoals = "Активные цели", todayMoney = "Финансы сегодня", todaySpent = "Потрачено сегодня",
    todayAllowed = "Можно потратить сегодня",
    approxInBase = { "≈ $it (по курсу ЦБ)" }, noFinanceYet = "Финансовых записей пока нет",
    noBudgetSet = "Бюджет не задан", q2NoTasksThisWeek = "На эту неделю задач нет",
    weekOf = { "Неделя: $it" }, coachTipTitle = "Совет AI-коуча",
    coachTipDefault = "Сегодня закончите один «большой камень» из II квадранта (важно, не срочно) до 09:00.",
    quickAddTask = "Быстро добавить задачу", taskName = "Название задачи",
    syncBadgeSignIn = "Нужен вход", syncBadgeAttention = "Нужно внимание",
    syncDiagnosticsTitle = "Состояние синхронизации",
    syncStateUpToDate = "Всё синхронизировано",
    syncStateWaiting = { "$it ${ruPlural(it, "изменение ждёт", "изменения ждут", "изменений ждут")} отправки" },
    syncStateSyncing = "Синхронизация...",
    syncStateOffline = "Нет соединения. Повторим автоматически, когда связь появится.",
    syncStateSignIn = "Сессия истекла. Войдите снова.",
    syncStateServer = "Проблема на сервере. Попробуйте позже.",
    syncStateRejected = {
        "$it ${ruPlural(it, "изменение не принято", "изменения не приняты", "изменений не принято")}. Отправьте снова или отмените."
    },
    syncLastSynced = { "Последняя синхронизация: $it" }, syncNeverSynced = "Ещё не синхронизировано",
    syncFailedAttempts = { "Неудачных попыток: $it" },
    syncRejectedItem = { entity, reason -> "$entity: $reason" },
    syncReasonLabel = ::ruSyncReason, syncEntityLabel = ::ruSyncEntity,
    syncRetryNow = "Повторить сейчас", syncDismiss = "Отменить все", syncClose = "Закрыть",
    localDataWipeFailed = "Не удалось удалить данные прежнего аккаунта на этом устройстве. Чтобы данные не смешались, приложение пока закрыто.",
    signOut = "Выйти из аккаунта",
    syncRetryChange = "Отправить снова", syncDiscardChange = "Отменить",
)

val EnStrings = AppStrings(
    language = AppLanguage.EN,
    tabToday = "Today", tabPlanner = "Plan", tabGoals = "Goals", tabFinance = "Money", tabAi = "AI",
    settingsTitle = "Profile and settings", darkTheme = "Dark theme", aiFinanceConsent = "Let AI use my finances",
    languageLabel = "Language",
    calendarTitle = "Calendar", calendarHint = "Tasks with a date show up in Google or your phone's calendar. Keep the link private.",
    calendarCreate = "Add to calendar", calendarOpen = "Open in calendar", calendarOff = "Turn off",
    calendarError = "Couldn't get the link. Check your connection.", close = "Close", save = "Save", cancel = "Cancel",
    aiTitle = "AI coach",
    aiGreeting = "Hi! Tell me your big goal and I'll break it into stages and tasks for this week.",
    aiDraftFallback = { "I drafted a 3-stage plan for \"$it\". Approve it and I'll add it to your goal tree." },
    aiQuotaLeft = { left, limit -> "$left of $limit AI requests left today" },
    aiLimitReached = { "You've used your AI requests. They come back after $it. You can still add goals and tasks by hand." },
    aiYearlyStep = { "$it — first-year step" },
    aiWeekTask = { "$it: a first 45-minute step" },
    aiAccepted = "Suggestion accepted: the goal and this week's task are saved!",
    aiPendingBadge = "AI suggestion · waiting for your approval",
    aiYearlyGoal = { "Yearly goal: $it" }, aiFirstWeekTask = { "Week 1 task: $it" },
    accept = "Accept", reject = "Reject", aiInputHint = "Type a goal or a question...", send = "Send",
    tagline = "A vision, your first goal and a weekly plan in 5 minutes",
    onboardingStep0 = "Plan your life on 7 levels", onboardingStep1 = "Life dashboard (4 key scores)",
    onboardingStep2 = "Your 80th birthday and your mission",
    signInTitle = "Sign in", signingIn = "Signing in...", signInGoogle = "Sign in with Google",
    tryAsGuest = "Try as a guest",
    googleUnavailable = "Google sign-in is not available on this device yet",
    googleFailed = "Google sign-in failed. Please try again.",
    serverUnreachable = "Could not reach the server",
    rateLife = "Rate your life today (0–100%)",
    areaHealth = "Health", areaWork = "Work and career", areaPlay = "Play and rest", areaLove = "Love and family",
    continueLabel = "Continue", missionTitle = "Personal mission statement",
    missionPrompt = "What would you like the people close to you to say about you? Write 2–3 sentences.",
    missionLabel = "My mission", startPlanning = "Start planning",
    financeTitle = "Money", transactionsTab = "Transactions", budgetTab = "Budget and savings",
    totalBalance = "Total balance", monthExpense = { "Spent this month: $it" },
    quickEntry = "Quick entry in plain words", quickEntryHint = "For example: lunch 12.50", add = "Add",
    recentTransactions = "Recent transactions", monthlyBudgets = "Monthly budgets", savingsGoals = "Savings goals",
    perMonthNeeded = { "Needed per month: $it" }, cashAccount = "Cash",
    noBudgets = "No budget set for this month", noSavingsGoals = "No savings goals yet",
    goalsTitle = "Goals", addGoal = "+ Goal", treeTab = "Tree", lifeMapTab = "Life map", odysseyTab = "Odyssey",
    newGoal = "New goal", goalName = "Goal name", goalWhy = "Why?",
    noLifeAreas = "No life areas set yet", noVisionYet = "No vision written for this area yet",
    noOdyssey = "No Odyssey plans yet. Ask the AI coach for 3 options.",
    odysseyVariant = { "Option $it" },
    odysseyScores = { r, l, c, h -> "Resources: $r% · Like it: $l% · Confidence: $c% · Coherence: $h%" },
    chosen = "Chosen",
    habitBuilderTitle = "Habit builder (4 laws)", habitName = "Habit name", habitIdentity = "I am someone who ...",
    habitMinimal = "2-minute version", createHabit = "Create habit",
    plannerTitle = "Planning", weeklyPlan = "Weekly plan", weeklyReview = "Weekly review",
    q2Label = "Quadrant II (important, not urgent)", q2Share = { "$it% of your time" }, bigRock = "Big rock",
    taskMeta = { min, status -> "$min min · Status: ${enStatus(status)}" }, taskStatus = ::enStatus,
    lessonsTitle = "Mistakes and lessons", lessonLabel = "My main lesson this week",
    influenceLabel = "Circle of influence: one step I will change next week",
    sharpenSaw = "Sharpen the saw (renewal in 4 areas)",
    renewPhysical = "Physical (exercise, sleep, food)", renewMental = "Mental (reading, learning, planning)",
    renewSocial = "Social and emotional (family, friends)", renewSpiritual = "Spiritual (values, gratitude)",
    reviewSaved = "Review saved ✓", saveReview = "Save weekly review",
    synced = "Synced", syncPending = { "Waiting ($it)" }, syncing = "Syncing...", offline = "Offline",
    todayTitle = "Today", todaySubtitle = "Today's focus and quick actions", mitTitle = "Most important tasks",
    mitEmpty = "Add an important task for today (+ button)",
    minutesQuadrant = { min, q -> "$min min · $q" }, todayHabits = "Today's habits", addHabit = "+ Habit",
    noHabits = "No habits yet", twoMinuteVersion = { "2 min: $it" },
    streakDays = { if (it == 1) "1 day" else "$it days" },
    activeGoals = "Active goals", todayMoney = "Today's money", todaySpent = "Spent today",
    todayAllowed = "Allowed today",
    approxInBase = { "≈ $it (central bank rate)" }, noFinanceYet = "No money records yet",
    noBudgetSet = "No budget set", q2NoTasksThisWeek = "No tasks planned for this week",
    weekOf = { "Week of $it" }, coachTipTitle = "AI coach tip",
    coachTipDefault = "Finish one Quadrant II \"big rock\" (important, not urgent) by 09:00 today.",
    quickAddTask = "Quick add task", taskName = "Task name",
    syncBadgeSignIn = "Sign in needed", syncBadgeAttention = "Needs attention",
    syncDiagnosticsTitle = "Sync status",
    syncStateUpToDate = "Everything is synced",
    syncStateWaiting = { if (it == 1) "1 change waiting to send" else "$it changes waiting to send" },
    syncStateSyncing = "Syncing...",
    syncStateOffline = "No connection. We'll retry automatically when you're back online.",
    syncStateSignIn = "Your session expired. Please sign in again.",
    syncStateServer = "The server has a problem. Please try again later.",
    syncStateRejected = {
        "${if (it == 1) "1 change was" else "$it changes were"} not accepted. Send again or discard."
    },
    syncLastSynced = { "Last synced: $it" }, syncNeverSynced = "Not synced yet",
    syncFailedAttempts = { "Failed attempts: $it" },
    syncRejectedItem = { entity, reason -> "$entity: $reason" },
    syncReasonLabel = ::enSyncReason, syncEntityLabel = ::enSyncEntity,
    syncRetryNow = "Retry now", syncDismiss = "Discard all", syncClose = "Close",
    localDataWipeFailed = "We couldn't remove the previous account's data from this device. To keep accounts apart, the app stays closed for now.",
    signOut = "Sign out",
    syncRetryChange = "Send again", syncDiscardChange = "Discard",
)
