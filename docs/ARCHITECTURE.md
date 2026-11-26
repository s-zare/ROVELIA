# ROVELIA – Architecture Document

## 1. Architectural Pattern
ROVELIA follows **MVVM (Model-View-ViewModel)** combined with **Clean Architecture Use Cases** and the **Repository Pattern** in pure Java 11:

1. **Presentation Layer (`com.smarttask.presentation.*`)**:
   - Single-Activity host (`MainActivity`) managing edge-to-edge window insets, `LocaleHelper` context wrapping, global task-creation FAB, and a 5-destination `BottomNavigationView` (`DashboardFragment`, `TasksFragment`, `CalendarFragment`, `StatisticsFragment`, `SettingsFragment`).
   - `ViewModel` classes expose immutable state via `LiveData` / `MediatorLiveData` and never hold references to `Activity`, `Fragment`, or `View` instances.
2. **Domain Layer (`com.smarttask.domain.*`)**:
   - Encapsulates deterministic business logic: `TaskValidator`, `OverdueCalculator`, `SaveTaskUseCase`, `CompleteTaskUseCase`, `DeleteTaskUseCase`, and `ComputeStatisticsUseCase`.
3. **Data Layer (`com.smarttask.data.*`)**:
   - `SmartTaskDatabase` (Room SQLite) with `TaskDao`, `CategoryDao`, `TagDao`, and `ReminderDao`.
   - `TaskRepository`, `CategoryRepository`, and `ReminderRepository` execute all write/transaction operations off the main thread via `AppExecutors.diskIO()`.
4. **Notifications & Background Scheduling (`com.smarttask.notifications.*`)**:
   - `ReminderScheduler` schedules exact or Doze-aware alarms via `AlarmManager` with immutable `PendingIntent`s.
   - `BootAndTimeChangeReceiver` enqueues `ReminderRescheduleWorker` (`WorkManager`) to restore upcoming alarms after device reboot or time/timezone changes.
   - `NotificationActionReceiver` handles the notification's complete and snooze (10 minutes) buttons.
   - `widget.TaskWidgetProvider` renders the home-screen widget; `SmartTaskApplication` refreshes it whenever the task table changes. `widget.QuickAddTileService` is the Quick Settings tile. Both open `MainActivity` with `ACTION_NEW_TASK`.
5. **Security Layer (`com.smarttask.security.*`)**:
   - `InputSanitizer`, `KeystoreCryptoManager` (`AndroidKeyStore` + PBKDF2-HMAC-SHA256 AES-256-GCM), `BackupExportImportManager`, and `SafeLogger`.

## 2. Namespace & Application ID Strategy
- `namespace = "com.smarttask"` matches the Java packages and generated `R`, `BuildConfig`, and ViewBinding classes.
- `applicationId = "com.mohammad.sam.smarttask"` identifies the independent app. A changed ID creates a separate app; export and import a backup to migrate old test data. The Java package and application ID are retained independently of the product name.
