# Quota Architecture

## 1. Обзов (Overview)
Приложение построено по принципам **Clean Architecture** + **MVI (Model-View-Intent)** на уровне Presentation.
Слоистая структура:
- **Presentation** — Jetpack Compose экраны, ViewModel, UI State, Events.
- **Domain** — Use Cases, Repository Interfaces, Domain Models, Business Logic.
- **Data** — Room Entities, DAO, Database, Repository Implementations, Mappers, DataStore.
- **DI** — Hilt Modules.
- **Core** — UI Theme, Reusable Components, Navigation, Constants.

---

## 2. Структура пакетов (Package Structure)

```
com.example.quota
├── core
│   ├── components          # Reusable Compose UI (Numpad, BottomSheet, ProgressBar, FlagButton)
│   ├── navigation          # NavHost, Routes, BottomNavigation
│   ├── theme               # Color, Type, Shape, Theme (Dark/Light)
│   └── util                # Extensions, Formatters, DateUtils
├── data
│   ├── local
│   │   ├── db              # Room Database, Migrations
│   │   ├── dao             # PeriodDao, TransactionDao, GoalDao, RegularPaymentDao
│   │   ├── entity          # PeriodEntity, TransactionEntity, GoalEntity, RegularPaymentEntity
│   │   └── datastore       # UserPreferencesDataStore (language, theme, currency)
│   ├── repository          # Repository implementations
│   └── mapper              # Entity <-> Domain Model mappers
├── domain
│   ├── model               # Domain models (Period, Transaction, Goal, RegularPayment, Category)
│   ├── repository          # Repository interfaces
│   ├── usecase             # Use Cases (CalculateDailyLimit, AddTransaction, GetPeriod, etc.)
│   └── util                # Rollover logic, BudgetCalculator
├── di
│   └── module              # Hilt Modules (DatabaseModule, RepositoryModule, UseCaseModule)
└── presentation
    ├── main
    │   ├── MainScreen.kt
    │   ├── MainViewModel.kt
    │   ├── MainContract.kt (State, Event, Effect)
    │   └── components      # DashboardHeader, DailyLimitDisplay, NumpadSection
    ├── analytics
    │   ├── AnalyticsScreen.kt
    │   ├── AnalyticsViewModel.kt
    │   ├── AnalyticsContract.kt
    │   └── components      # PieChartSection, BarChartSection
    ├── goals
    │   ├── GoalsScreen.kt
    │   ├── GoalsViewModel.kt
    │   ├── GoalsContract.kt
    │   └── components      # GoalCard, GoalBottomSheet
    ├── settings
    │   ├── SettingsScreen.kt
    │   ├── SettingsViewModel.kt
    │   ├── SettingsContract.kt
    │   └── components      # LanguageSelector, PeriodPicker, BudgetInput
    └── common              # BaseViewModel, UI State wrappers (Loading, Error, Success)
```

---

## 3. Слоистая архитектура (Layer Details)

### 3.1 Presentation Layer (MVI)
Каждый экран имеет:
- **Contract** — `State`, `Event`, `Effect` (однонаправленный поток данных).
- **ViewModel** — наследует `BaseViewModel`, обрабатывает `Event`, обновляет `State`, эмитит `Effect`.
- **Screen** — Compose-функция, наблюдает за `State`, отправляет `Event`.

**State** — immutable data class, содержит всё состояние UI.
**Event** — sealed class, описывает действия пользователя (нажатие кнопки, ввод текста).
**Effect** — side effects (навигация, Toast, BottomSheet).

### 3.2 Domain Layer
- **Models** — чистые data classes без Android-зависимостей.
- **Use Cases** — одна задача = один use case. Например: `CalculateDailyLimitUseCase`, `AddTransactionUseCase`.
- **Repository Interface** — абстракция над источником данных.
- **BudgetCalculator** — чистая функция расчета `daily_limit` по формуле из spec.

### 3.3 Data Layer
- **Room Database** — `QuotaDatabase` с entities: `PeriodEntity`, `TransactionEntity`, `GoalEntity`, `RegularPaymentEntity`.
- **DAO** — CRUD + запросы для аналитики (SUM, GROUP BY).
- **DataStore** — хранение настроек пользователя (язык, тема, валюта, rollover_mode).
- **Repository Impl** — реализация интерфейсов, работа с DAO и DataStore, маппинг.

### 3.4 DI Layer (Hilt)
- `DatabaseModule` — предоставляет `QuotaDatabase`, DAO instances.
- `RepositoryModule` — binds interfaces to implementations.
- `UseCaseModule` — предоставляет UseCase instances.
- `AppModule` — `ApplicationContext`, `DataStore`.

---

## 4. Навигация (Navigation)

```kotlin
sealed class Screen(val route: String) {
    object Main : Screen("main")
    object Analytics : Screen("analytics")
    object Goals : Screen("goals")
    object Settings : Screen("settings")
}
```

- `BottomNavigation` — 3 таба: Main, Analytics, Goals.
- Settings — открывается как BottomSheet или отдельный destination через шестеренку на Main.
- Category BottomSheet — открывается при нажатии Enter на MainScreen.
- Goal BottomSheet — открывается при нажатии "Пополнить" на GoalsScreen.

---

## 5. Локализация (Localization)

- Ресурсы `strings.xml` для RU и EN (`values`, `values-ru`).
- Переключение языка через `LocaleHelper` + `AppCompatDelegate.setApplicationLocales()` (API 33+) или `Context.createConfigurationContext()` (fallback).
- Сохранение выбора в `DataStore`.
- Кнопка-флаг на главном экране и в настройках.

---

## 6. Тема (Theme)

- Material Design 3 с кастомной палитрой (см. spec.md).
- `DarkTheme` — primary, by default.
- `LightTheme` — вариант с инвертированными цветами.
- Цвета определены в `core.theme.Color`.
- Типографика — `core.theme.Type`.

---

## 7. Ключевые компоненты (Core Components)

### 7.1 Numpad
- Custom `4x4` Grid Compose.
- Кнопки 1-9, 0, `.`, Backspace, Enter.
- Enter — оранжевая кнопка, занимает 2 строки.
- State: `inputAmount: String`, управляется из ViewModel.

### 7.2 Category BottomSheet
- `ModalBottomSheet` (Material3).
- Список предустановленных категорий с иконками/эмодзи.
- Поле для заметки (optional).
- Кнопка подтверждения.

### 7.3 Charts (Analytics)
- **Pie Chart** — кастомный Canvas или Vico (если добавим).
- **Bar Chart** — сравнение лимита vs факт.
- Плейсхолдеры для MVP, реализация позже.

---

## 8. План реализации (Implementation Roadmap)

### Phase 1: Foundation (Фундамент)
1. Обновить Gradle: добавить Hilt, Room, Navigation, DataStore, KSP.
2. Создать структуру пакетов.
3. Создать `Application` class с `@HiltAndroidApp`.
4. Создать `Theme`, `Color`, `Type` в `core.theme`.
5. Настроить `AndroidManifest.xml` (Application class, localeConfig).

### Phase 2: Data Layer (Данные)
1. Room Entities + DAO + Database.
2. DataStore (Preferences).
3. Repository interfaces + implementations.
4. Mappers.
5. Hilt Modules (Database, Repository).

### Phase 3: Domain Layer (Бизнес-логика)
1. Domain Models.
2. Use Cases (CalculateDailyLimit, AddTransaction, GetPeriod, etc.).
3. BudgetCalculator (чистая функция).
4. Hilt Module (UseCase).

### Phase 4: Presentation — Main Screen (Главный экран)
1. MainContract (State, Event, Effect).
2. MainViewModel + BaseViewModel.
3. Custom Numpad component.
4. DashboardHeader, DailyLimitDisplay, InputField.
5. Category BottomSheet.
6. Compose Screen + Navigation.

### Phase 5: Presentation — Settings, Analytics, Goals
1. Settings Screen (Setup Period, Language Switcher).
2. Analytics Screen (Pie/Bar placeholders).
3. Goals Screen (List, Progress, BottomSheet).
4. Bottom Navigation.

### Phase 6: Polish (Шлифовка)
1. Языковая кнопка (RU/EN) с флагом.
2. Widget (AppWidgetProvider).
3. Push Notifications (WorkManager + NotificationManager).
4. Export (CSV/JSON).
5. Rollover logic (midnight check).
6. Тесты.

---

## 9. Технические решения (Key Decisions)

| Вопрос | Решение | Обоснование |
|--------|---------|-------------|
| DI | Hilt | Стандарт Android, интеграция с ViewModel, Room |
| DB | Room | Нативный ORM, корутины, Flow |
| Навигация | Navigation Compose | Declarative, интеграция с BottomNav |
| MVI vs MVVM | MVI | Однонаправленный поток, предсказуемое состояние |
| Charts | Custom Canvas / Vico | Минимальные зависимости, полный контроль |
| Локализация | DataStore + LocaleHelper | Без перезапуска, сохранение выбора |
| Rollover | WorkManager (midnight) | Надежный запуск фоновой задачи |

