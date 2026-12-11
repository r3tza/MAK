# Plan

Zakres gałęzi obejmuje I-113, I-116, I-114 i I-117. Kod I-113, I-116 i I-114 jest gotowy i czeka na odbiór na telefonie. Ich stan jest w `QUEUE.md`, a decyzje w `LOG.md`, we wpisach z 2026-11-22. Ten plan opisuje I-117.

Gałąź `task/I-113-update-install-and-notifications` od `origin/main` z 2026-11-19. Plan I-117 trafia do pull requesta tej gałęzi. Użytkownik 2026-12-11 zdecydował, że implementacja I-117 powstanie na osobnej gałęzi od `origin/main`. Decyzje I-117 są w `LOG.md`, we wpisie z 2026-12-11.

Zasady dla wykonawcy:

- Windows: `gradlew.bat`, Python przez `py` (`STACK.md`, sekcja „Narzędzia”). Po zmianie plików `docs/*.md` uruchom `py scripts/check_map.py` (kod 0).
- Czytaj tylko pliki wymienione w kroku. Jeśli nazwa w kodzie różni się od planu, zachowaj cel kroku i opisz różnicę w commicie.
- Emulator: AVD telefonu dostępny na tym komputerze, z 2048 MiB (`STACK.md`, sekcja „Narzędzia”). `connectedDebugAndroidTest` odinstalowuje aplikację. Przed ręcznym sprawdzeniem uruchom `gradlew.bat installDebug`.
- Teksty dla użytkownika piszesz dokładnie tak, jak w planie. Bez znaków `·`, `—` i strzałek.
- Funkcja ma w interfejsie i w dokumentach zawsze nazwę „Kalendarz Google”. Samo słowo „kalendarz” oznacza w MAK kalendarz akademicki albo widok „Kalendarz” w „Planie”.
- Nowy kod funkcji trafia do pakietu `dev.retza.mak.googlecalendar`. Pakiet nie zależy od `ui`.
- Po kroku zaktualizuj wiersz I-117 w `QUEUE.md` (status i krótkie „Zrobione: główne klasy i testy”).

## 1. Wylicz wydarzenia Kalendarza Google z planu (I-117)

Cel. Zamień aktywny plan na listę wydarzeń: jedno wydarzenie na każde zajęcia, które się odbywają, w całym semestrze, bez kierunków ukrytych na telefonie. Ostatnia linia opisu niesie znacznik semestru. Skrót listy pozwala później wykryć, że plan zmienił się po wysłaniu. Kod jest czystym Kotlinem bez Androida i ma testy JVM. Krok zapisuje też granice funkcji w `ARCHITECTURE.md` i `PRODUCT.md`.

Pliki do przeczytania: `LOG.md` (wpis z 2026-12-11), `ARCHITECTURE.md` (sekcje 2, 5, 7 i 8), `domain/ActivePlanProvider.kt`, `domain/ScheduleResolver.kt`, `domain/Models.kt`, `ui/components/ClassCard.kt` (`classCardDescription`, etykiety notatek) i `app/src/test/java/dev/retza/mak/domain/ScheduleResolverTest.kt` (budowanie danych testowych).

Pliki do zmiany:

- nowy `app/src/main/java/dev/retza/mak/googlecalendar/CalendarEventDrafts.kt`,
- nowy `app/src/test/java/dev/retza/mak/googlecalendar/CalendarEventDraftsTest.kt`,
- `docs/ARCHITECTURE.md`, `docs/PRODUCT.md` i `docs/QUEUE.md`.

Zmiany w kolejności wykonania:

1. W `ARCHITECTURE.md`:
   - W sekcji 2, po zdaniu o sieci, dopisz: „Opcjonalny Kalendarz Google zapisuje zajęcia w kalendarzu konta Google na telefonie, a do Google przesyła je Android (I-117).”
   - W sekcji 5 dodaj pakiet `googlecalendar` (zapis zajęć w Kalendarzu Google przez kalendarz telefonu) do listy pakietów i do zdania o pakietach, które nie zależą od `ui`.
   - W sekcji 7, po punkcie „Synchronizacja”, dodaj punkt „**Kalendarz Google** (`googlecalendar`, decyzja użytkownika z 2026-12-11, I-117)”. Opisz w nim reguły z kroków 1 i 2: funkcja jest opcjonalna i domyślnie wyłączona, zapis idzie przez `CalendarContract` tylko do wybranego kalendarza konta Google, którego użytkownik jest właścicielem, ostatnia linia opisu niesie znacznik semestru, wysłanie zbiera stare wydarzenia, dodaje nowe i dopiero potem usuwa stare, zapytania pomijają wiersze `DELETED = 1`, operacje biegną w jednej unikalnej pracy WorkManager, wysłanie jest tylko ręczne, a funkcja nie dodaje zakresu OAuth.
   - W sekcji 8, punkt 14, dopisz, że wybór Kalendarza Google i stan wysłania leżą w `noBackupFilesDir`, bo numer kalendarza należy do jednego telefonu.
2. W `PRODUCT.md`, w liście „Główne założenia”, po punkcie o sieci dodaj: „opcjonalne wysyłanie zajęć do Kalendarza Google przez kalendarz telefonu (rozszerzenie zlecone 2026-12-11);”.
3. W `CalendarEventDrafts.kt` dodaj `data class CalendarEventDraft(val date: LocalDate, val start: LocalTime, val end: LocalTime, val title: String, val location: String?, val description: String)`.
4. Dodaj `fun calendarEventDrafts(visible: VisiblePlanData, provider: ActivePlanProvider): List<CalendarEventDraft>`. Kalendarze semestru to kalendarze przypisań z `semesterPrograms` o `semesterId` równym `semester.id`. Bez kalendarzy wynik jest pusty. Zakres dni biegnie od najwcześniejszego `startDate` do najpóźniejszego `endDate` tych kalendarzy. Zakres obejmuje też każdy `targetDate` z `occurrenceChanges` zajęć semestru. Dla każdego dnia weź `provider.schedule(visible, date).occurrences`. Odwołane terminy są w osobnej liście `cancelled`, więc nie trafiają do wyniku. Wynik ma kolejność dni, a w obrębie dnia kolejność resolvera.
5. Tytuł to `classItem.name`. Jeśli `classItem.type` nie jest pusty i nie równa się „Inne”, dopisz „, ” i typ z małej pierwszej litery w polskim `Locale`, np. „Analiza matematyczna, ćwiczenia”.
6. Miejsce to niepuste `room` i `building` wystąpienia złączone przez „, ”. Bez obu pól miejsce jest `null`. Nie dodawaj „Sala niepodana”.
7. Opis składa się z linii w tej kolejności, każdej tylko przy niepustej wartości:
   - „Prowadzący: {teacherName}”,
   - „Grupa: {classItem.group}”,
   - „Kierunek: {studyProgram.name}”,
   - „Przeniesione z {data}” dla terminu, którego `date` różni się od `originalDate`, np. „Przeniesione z 12 listopada”,
   - „Notatka do zajęć: {classNote}”,
   - „Notatka do terminu: {occurrenceNote.body}”.

   Po nich stoi pusta linia, jeśli była choć jedna linia, a na końcu znacznik. Formatter `d MMMM` zdefiniuj w pakiecie z polskim `Locale`, bo pakiet nie może używać `ui/PlanMapping.kt`.
8. Dodaj znacznik: `fun makMarker(semesterId: Long) = "Dodane przez MAK (semestr $semesterId)"` i `fun markedSemesterId(description: String?): Long?`. Druga funkcja zwraca numer tylko wtedy, gdy ostatnia niepusta linia opisu ma dokładnie postać `Dodane przez MAK (semestr <liczba>)`. Dodaj `const val MAK_MARKER_QUERY = "Dodane przez MAK (semestr "` dla zapytania z kroku 2. Komentarz przy znaczniku mówi, że jego tekst jest trwałym kontraktem: każda zmiana osieroci wydarzenia w kalendarzach użytkowników.
9. Dodaj `fun calendarFingerprint(semesterId: Long, drafts: List<CalendarEventDraft>): String`. Zwraca SHA-256 w zapisie szesnastkowym z numeru semestru i pól wszystkich wydarzeń w kolejności listy. Pola rozdziel znakiem `\u0000`, a wydarzenia znakiem `\u0001`, bo opis zawiera znaki nowej linii.

Testy w `CalendarEventDraftsTest`, jeden test na regułę:

- zajęcia ukrytego kierunku nie trafiają do wyniku (dane przez `visibleTo` z `hiddenProgramIds`),
- odwołany termin nie trafia do wyniku,
- przeniesiony termin jest w dniu docelowym z linią „Przeniesione z {data}”, także gdy dzień docelowy leży po końcu kalendarza,
- zajęcia cykliczne w dniu wolnym nie trafiają do wyniku, a jednorazowe w tym dniu trafiają,
- przy dwóch kalendarzach o różnych datach wynik obejmuje dni obu,
- tytuł z typem oraz tytuł bez typu dla „Inne” i pustego typu,
- miejsce z samej sali, z sali i budynku oraz `null` bez obu,
- kolejność linii opisu, pominięte puste pola, znacznik w ostatniej linii i opis z samym znacznikiem bez pustej linii,
- `markedSemesterId` dla poprawnego znacznika, dla notatki „dodane przez Mak (semestr 3)” w środku opisu (`null`) i dla znacznika poza ostatnią linią (`null`),
- skrót jest ten sam dla równych list i inny po zmianie sali jednego wystąpienia albo numeru semestru.

Przypadki brzegowe: semestr bez kalendarzy, wszystkie kierunki ukryte (pusta lista), zajęcia jednorazowe, kolizje (oba wydarzenia trafiają do wyniku), długa notatka bez skracania, typy „Egzamin” i „Zaliczenie”, dni zmiany czasu w marcu i październiku. Wydarzenia mają lokalną godzinę, a strefę dodaje krok 2.

Weryfikacja:

1. Uruchom `gradlew.bat --offline :app:testDebugUnitTest --tests "dev.retza.mak.googlecalendar.*"`.
2. Uruchom `py scripts/check_map.py` (kod 0) i przejrzyj diff.

Kryterium zakończenia. Testy przechodzą. `calendarEventDrafts` zwraca wydarzenia całego semestru zgodnie z regułami tego kroku. `ARCHITECTURE.md` i `PRODUCT.md` opisują granice funkcji. Commit `feat: build google calendar events from the plan`.

## 2. Zapisuj i usuwaj zajęcia w kalendarzu telefonu (I-117)

Cel. Dodaj warstwę, która czyta kalendarze kont Google na telefonie, zapisuje wydarzenia z kroku 1 i usuwa wydarzenia MAK. Wysłanie zastępuje wydarzenia tego samego semestru w wybranym kalendarzu i nie rusza innych wydarzeń. Operacje biegną jedna po drugiej w unikalnej pracy WorkManager, więc wyjście z ekranu ich nie przerywa. Stan funkcji leży w `noBackupFilesDir`. Krok nie zmienia interfejsu.

Pliki do przeczytania: `ARCHITECTURE.md` (sekcja 7, punkty „Synchronizacja” i „Kalendarz Google”, oraz sekcja 8, punkt 14), `sync/SyncStateStore.kt` (wzór stanu w `noBackupFilesDir`), `sync/SyncWork.kt` (wzór pracy i fabryki), `MakApplication.kt`, `di/AppModule.kt`, `data/ActivePlanSource.kt`, `AndroidManifest.xml`, `res/xml/data_extraction_rules.xml`, `app/src/androidTest/java/dev/retza/mak/di/KoinGraphTest.kt` i `app/src/test/java/dev/retza/mak/widget/WidgetPlanLoaderTest.kt` (budowanie `ActivePlanSource` w testach).

Pliki do zmiany:

- `app/src/main/AndroidManifest.xml`,
- nowe pliki w `googlecalendar/`: `DeviceCalendar.kt`, `GoogleCalendarStore.kt`, `GoogleCalendarExporter.kt` i `GoogleCalendarWork.kt`,
- `sync/SyncWork.kt`, `di/AppModule.kt` i w razie potrzeby `MakApplication.kt` (wspólna fabryka pracy),
- nowe testy `app/src/test/java/dev/retza/mak/googlecalendar/GoogleCalendarExporterTest.kt` i `app/src/androidTest/java/dev/retza/mak/googlecalendar/DeviceCalendarTest.kt`,
- `KoinGraphTest.kt`, jeśli wymienia definicje, i `docs/QUEUE.md`.

Zmiany w kolejności wykonania:

1. W manifeście dodaj `READ_CALENDAR`, `WRITE_CALENDAR` i `READ_SYNC_SETTINGS`. Ostatnie jest zwykłym uprawnieniem do odczytu ustawienia synchronizacji konta.
2. W `DeviceCalendar.kt` dodaj `data class DeviceCalendarInfo(val id: Long, val accountName: String, val ownerAccount: String, val displayName: String)` i interfejs `DeviceCalendar` z funkcjami:
   - `ownedCalendars()` zwraca wiersze `CalendarContract.Calendars` z `ACCOUNT_TYPE` równym typowi konta i `CALENDAR_ACCESS_LEVEL = CAL_ACCESS_OWNER`, posortowane po `ACCOUNT_NAME` i `CALENDAR_DISPLAY_NAME`.
   - `calendar(id: Long)` zwraca ten sam rodzaj wiersza albo `null`.
   - `makEventIds(calendarId: Long, semesterId: Long?)` czyta `Events` z `CALENDAR_ID = ?`, `DELETED = 0` i `DESCRIPTION LIKE ?` z wartością `%` + `MAK_MARKER_QUERY` + `%`, a potem filtruje wynik przez `markedSemesterId`. `semesterId == null` przyjmuje każdy semestr.
   - `insert(calendarId: Long, zone: ZoneId, drafts: List<CalendarEventDraft>)` używa `ContentProviderOperation.newInsert(Events.CONTENT_URI)` z `CALENDAR_ID`, `DTSTART` i `DTEND` w milisekundach z `ZonedDateTime.of(date, time, zone)`, `EVENT_TIMEZONE = zone.id`, `TITLE`, `EVENT_LOCATION`, `DESCRIPTION` i `AVAILABILITY = AVAILABILITY_BUSY`. Nie dodaje przypomnień ani gości.
   - `delete(ids: List<Long>)` używa `newDelete` na `ContentUris.withAppendedId(Events.CONTENT_URI, id)`.
   - `enableSync(calendarId: Long)` ustawia `VISIBLE = 1` i `SYNC_EVENTS = 1` w `Calendars`.
   - `isAccountSyncEnabled(accountName: String)` zwraca `ContentResolver.getMasterSyncAutomatically()` i `ContentResolver.getSyncAutomatically(Account(accountName, accountType), CalendarContract.AUTHORITY)`.

   Implementacja `ContentResolverDeviceCalendar(resolver: ContentResolver, accountType: String)` wysyła `applyBatch` w paczkach. Paczka ma najwyżej 100 operacji i najwyżej 100 000 znaków tytułów, miejsc i opisów. Definicja Koin w `di/AppModule.kt` podaje `accountType = "com.google"`.
3. W `GoogleCalendarStore.kt` dodaj `@Serializable data class GoogleCalendarState(val calendar: SavedCalendar? = null, val lastSent: LastSent? = null, val unfinished: Boolean = false, val problem: GoogleCalendarProblem? = null)`. `SavedCalendar` ma pola `id`, `accountName`, `ownerAccount` i `displayName`. `LastSent` ma pola `atMillis`, `semesterId`, `eventCount` i `fingerprint`. Dodaj `enum class GoogleCalendarProblem { PERMISSION_MISSING, CALENDAR_MISSING, NO_SEMESTER, WRITE_FAILED }`. Interfejs `GoogleCalendarStateStore` ma `val state: StateFlow<GoogleCalendarState>` i `fun update(transform: (GoogleCalendarState) -> GoogleCalendarState)`. Implementacja zapisuje JSON w `File(context.noBackupFilesDir, "google_calendar.json")` przez `android.util.AtomicFile`. Nieczytelny albo brakujący plik daje stan domyślny, czyli funkcję wyłączoną. Nie dodawaj pliku do `data_extraction_rules.xml`.
4. `GoogleCalendarExporter` dostaje `DeviceCalendar`, `GoogleCalendarStateStore`, `ActivePlanSource`, `ActivePlanProvider`, `Clock` i `CalendarPermission`. `CalendarPermission` to interfejs z `fun granted(): Boolean`. Jego implementacja sprawdza `READ_CALENDAR` i `WRITE_CALENDAR` przez `ContextCompat.checkSelfPermission`. Operacje:
   - `send()`:
     1. Bez uprawnień zapisz `PERMISSION_MISSING` i zakończ.
     2. Sprawdź kalendarz: `calendar(saved.id)` musi mieć to samo `accountName` i `ownerAccount` co zapisany. Inaczej zapisz `CALENDAR_MISSING` i zakończ.
     3. Weź `activePlanSource.observeActive().first()`. Bez semestru zapisz `NO_SEMESTER` i zakończ.
     4. Policz `calendarEventDrafts(inputs.data.visibleTo(inputs.display), provider)`.
     5. Zapisz `unfinished = true`.
     6. Zbierz `makEventIds(calendarId, semesterId)`.
     7. Wywołaj `insert` ze strefą `ZoneId.systemDefault()`.
     8. Usuń zebrane identyfikatory.
     9. Zapisz `lastSent` z czasem z `Clock`, liczbą wydarzeń, numerem semestru i skrótem. Ustaw `unfinished = false` i `problem = null`.
   - `deleteAll()` po sprawdzeniu uprawnień i kalendarza usuwa `makEventIds(calendarId, null)` i czyści `lastSent` oraz `unfinished`.
   - `choose(calendarId: Long, deleteFromPrevious: Boolean)` przy `deleteFromPrevious` usuwa wydarzenia MAK ze starego kalendarza, jeśli stary kalendarz przechodzi sprawdzenie z punktu 2. Potem zapisuje nowy kalendarz, wywołuje `enableSync` i czyści `lastSent`, `unfinished` i `problem`.
   - `disable(deleteEvents: Boolean)` przy `deleteEvents` wywołuje `deleteAll()`, a potem zapisuje stan domyślny.

   `SecurityException` zapisuje `PERMISSION_MISSING`. Inny wyjątek poza `CancellationException` zapisuje `WRITE_FAILED`. `unfinished` zostaje wtedy bez zmian, a stare wydarzenia zostają, bo usuwanie następuje po dodaniu.
5. W `GoogleCalendarWork.kt` dodaj `enum class CalendarOperation { SEND, DELETE_ALL, CHOOSE, DISABLE }`, `GoogleCalendarWorker` (`CoroutineWorker`) i `GoogleCalendarWorkScheduler`. Scheduler ma `fun enqueue(operation: CalendarOperation, calendarId: Long = -1, deleteEvents: Boolean = false)` oraz `val isWorking: Flow<Boolean>` z `getWorkInfosForUniqueWorkFlow`, prawdziwe przy stanie `ENQUEUED` albo `RUNNING`. Praca ma jedną nazwę unikalną `google-calendar`, politykę `ExistingWorkPolicy.APPEND_OR_REPLACE` i nie wymaga sieci. Praca zawsze zwraca `Result.success()`, a problem trafia do stanu.
6. Dodaj `GoogleCalendarWorkerFactory`. Jedynym `WorkerFactory` w grafie Koin zostaje `DelegatingWorkerFactory` z `SyncWorkerFactory` i `GoogleCalendarWorkerFactory`. `MakApplication` nadal pobiera jeden `WorkerFactory`.

Testy `GoogleCalendarExporterTest` (JVM) używają atrapy `DeviceCalendar` w pamięci, która zapisuje kolejność wywołań, atrapy magazynu stanu i stałego `Clock`. Plan zbuduj przez `ActivePlanSource` tak jak `WidgetPlanLoaderTest`. Jeden test na regułę:

- wysłanie dodaje nowe wydarzenia przed usunięciem starych i zostawia tylko nowe wydarzenia semestru,
- wysłanie nie rusza wydarzeń innego semestru, wydarzeń bez znacznika ani wydarzeń w innym kalendarzu,
- brak uprawnień zapisuje `PERMISSION_MISSING` bez wywołań kalendarza,
- kalendarz o innym `ownerAccount` zapisuje `CALENDAR_MISSING` bez zapisu,
- brak aktywnego semestru zapisuje `NO_SEMESTER`,
- błąd przy dodawaniu zapisuje `WRITE_FAILED`, zostawia `unfinished = true` i stare wydarzenia,
- udane wysłanie zapisuje `lastSent` z czasem, liczbą, numerem semestru i skrótem,
- `deleteAll()` usuwa wydarzenia MAK wszystkich semestrów tylko w wybranym kalendarzu,
- `choose` z usunięciem czyści stary kalendarz i wywołuje `enableSync` dla nowego, a bez usunięcia zostawia stary kalendarz,
- `disable(false)` zostawia wydarzenia, `disable(true)` je usuwa, a oba wyłączają funkcję.

Test `DeviceCalendarTest` działa na emulatorze. Uprawnienia nadaje przez `InstrumentationRegistry.getInstrumentation().uiAutomation.grantRuntimePermission`. W `@Before` tworzy kalendarz lokalny przez URI adaptera synchronizacji (`CALLER_IS_SYNCADAPTER`, `ACCOUNT_TYPE_LOCAL`, `CAL_ACCESS_OWNER`) i drugi kalendarz z `CAL_ACCESS_EDITOR`. Implementację tworzy z `accountType = CalendarContract.ACCOUNT_TYPE_LOCAL`. W `@After` usuwa oba kalendarze. Sprawdza:

- lista zawiera tylko kalendarz właściciela,
- 250 wydarzeń zapisuje się w kilku paczkach z poprawnymi polami,
- `DTSTART` zajęć o 10:00 w dniu zmiany czasu, 28 marca 2027 w strefie `Europe/Warsaw`, odpowiada 10:00 czasu lokalnego,
- `makEventIds` filtruje po semestrze i pomija wiersz z `DELETED = 1`. Taki wiersz powstaje po wstawieniu wydarzenia z `_SYNC_ID` przez URI adaptera i usunięciu go zwykłym URI,
- `delete` usuwa wydarzenia, a `enableSync` ustawia `VISIBLE` i `SYNC_EVENTS`.

Przypadki brzegowe: uprawnienie odebrane w trakcie pracy, kalendarz usunięty z konta, inny kalendarz z tym samym numerem po przywróceniu kopii, pusty semestr (usunięcie bez dodania), dwie operacje jedna po drugiej, opis z bardzo długą notatką. Po śmierci procesu WorkManager uruchamia pracę ponownie, a ponowne wysłanie usuwa częściowo dodane wydarzenia, bo mają ten sam znacznik.

Weryfikacja:

1. Uruchom `gradlew.bat --offline :app:testDebugUnitTest --tests "dev.retza.mak.googlecalendar.*"`.
2. Uruchom `gradlew.bat --offline connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=dev.retza.mak.googlecalendar.DeviceCalendarTest,dev.retza.mak.di.KoinGraphTest"` na jednym AVD z 2048 MiB. Zapisz nazwę AVD i wynik.
3. Uruchom `gradlew.bat --offline lintDebug` i przejrzyj diff.

Kryterium zakończenia. Testy przechodzą. Wysłanie w atrapie i w kalendarzu lokalnym emulatora zastępuje wydarzenia semestru bez duplikatów i nie rusza innych wydarzeń. Stan leży poza kopią Androida. Commit `feat: write classes to the phone calendar`.

## 3. Przygotuj makietę sekcji „Kalendarz Google” do akceptacji (I-117)

Cel. Pokaż użytkownikowi wygląd sekcji, zanim powstanie interfejs (`WORKFLOW.md`, sekcja „Planowanie”). Makieta używa istniejących komponentów ekranu „Synchronizacja Google” i tekstów z kroku 4.

Pliki do przeczytania: `ARCHITECTURE.md` (sekcja 4), `FEATURES.md` (sekcja „Ustawienia i dane”), `ui/settings/SyncScreen.kt`, `ui/settings/SettingsScreen.kt` (`SettingsNavigationRow`, `notificationsStatus`) oraz komponenty `MakNoteBanner`, `MakDialog`, `MakSecondaryAction` i `MakHelperText` w `ui/components`.

Pliki do zmiany: brak w kodzie. Makieta powstaje poza repozytorium albo w `build/`.

Zmiany w kolejności wykonania:

1. Przygotuj makietę HTML przy 320 dp w motywie jasnym i ciemnym, tak jak `gradient-kierunku.html` przy I-112. Pokaż sekcję wyłączoną z radą, dialog wyboru kalendarza z listą i z pustą listą, sekcję po wysłaniu, sekcję z komunikatem o zmianie planu, brak dostępu, niezakończone wysyłanie, ostrzeżenie o wyłączonej synchronizacji konta, dialogi usunięcia, wyłączenia i zmiany kalendarza oraz wiersz „Synchronizacja Google” w ustawieniach z drugą linią.
2. Zatrzymaj pracę i poproś użytkownika o akceptację. Zmiany tekstów i układu wpisz do kroku 4, a decyzję dopisz do wpisu z 2026-12-11 w `LOG.md`.

Testy: brak.

Przypadki brzegowe: długa nazwa kalendarza i konta, tekst 200%, kilka komunikatów naraz.

Weryfikacja: makieta pokazuje wszystkie stany z punktu 1 w obu motywach.

Kryterium zakończenia. Użytkownik zaakceptował wariant, a krok 4 zawiera przyjęte teksty. Bez akceptacji nie zaczynaj kroku 4. Zmiany `PLAN.md` i `LOG.md` z tego kroku trafiają do commitu kroku 4.

## 4. Dodaj sekcję „Kalendarz Google” na ekranie „Synchronizacja Google” (I-117)

Cel. Udostępnij funkcję na ekranie „Synchronizacja Google”. Sekcja działa niezależnie od połączenia z Dyskiem. Pozycja „Synchronizacja Google” w ustawieniach pokazuje w drugiej linii, że zajęcia w Kalendarzu Google są nieaktualne albo funkcja wymaga działania. Krok aktualizuje opis prywatności w aplikacji i w `PRIVACY.md`.

Pliki do przeczytania: makieta i decyzja z kroku 3, `FEATURES.md` (sekcja „Ustawienia i dane”), `ARCHITECTURE.md` (sekcje 4 i 5), `SYNC.md` (sekcja „Interfejs”), `PRIVACY.md`, `ui/settings/SyncScreen.kt`, `ui/settings/SyncViewModel.kt`, `ui/settings/SettingsScreen.kt`, `ui/SettingsRoutes.kt`, `MainActivity.kt` (zgody i `onOpenAppSettings`), `ui/settings/AboutScreen.kt` i `text/PolishPlural.kt`.

Pliki do zmiany:

- nowe `ui/settings/GoogleCalendarViewModel.kt` i `ui/settings/GoogleCalendarSection.kt`,
- `ui/settings/SyncScreen.kt`, `ui/settings/SettingsScreen.kt`, `ui/SettingsRoutes.kt`, `MainActivity.kt` i miejsce, które przekazuje ViewModele do `settingsRoute`,
- `ui/settings/AboutScreen.kt`,
- testy: nowy `app/src/test/java/dev/retza/mak/ui/settings/GoogleCalendarViewModelTest.kt` oraz `SyncScreenTest.kt`, `SettingsScreenTest.kt`, `AboutScreenTest.kt` i `KoinGraphTest.kt`,
- `docs/FEATURES.md`, `docs/ARCHITECTURE.md`, `docs/SYNC.md`, `docs/PRIVACY.md`, `docs/MAP.md` i `docs/QUEUE.md`.

Zmiany w kolejności wykonania:

1. `GoogleCalendarViewModel` żyje w zakresie `MainActivity`, jak `SyncViewModel`, bo jego stan jest potrzebny w ustawieniach. Składa `GoogleCalendarUiState` ze stanu magazynu, `GoogleCalendarWorkScheduler.isWorking`, zgody odświeżanej przy `ON_RESUME`, `isAccountSyncEnabled` i skrótu aktywnego planu. Skrót liczy `calendarEventDrafts` i `calendarFingerprint` na `Dispatchers.Default` przez `mapLatest` ze strumienia `ActivePlanSource.observeActive()`. `planChanged` jest prawdą, gdy istnieje `lastSent`, a para z numerem aktywnego semestru i skrótem różni się od zapisanej. Brak aktywnego semestru przy istniejącym `lastSent` też daje `planChanged`. Akcje kolejkują operacje przez `GoogleCalendarWorkScheduler`.
2. W `MainActivity` dodaj `ActivityResultContracts.RequestMultiplePermissions` dla `READ_CALENDAR` i `WRITE_CALENDAR`. Po zgodzie otwórz wybór kalendarza. Po odmowie sprawdź `shouldShowRequestPermissionRationale(READ_CALENDAR)`. Wartość `false` oznacza trwałą odmowę, więc sekcja pokazuje komunikat z akcją „Otwórz ustawienia aplikacji”, która używa istniejącego `onOpenAppSettings`.
3. Sekcja wyłączona stoi pod treścią synchronizacji Dysku, a nad listą „Poprzednie wersje”. Ma nagłówek „Kalendarz Google”, tekst „MAK może zapisać zajęcia aktywnego semestru jako wydarzenia w wybranym kalendarzu Google na tym telefonie. Android prześle je na Twoje konto Google.” i tekst pomocniczy „Najlepiej utwórz na calendar.google.com osobny kalendarz, np. „Zajęcia”. Łatwo go wtedy ukryć albo usunąć.”. Akcja `MakSecondaryAction` „Wybierz kalendarz Google” prosi o zgodę, gdy jej brak, a potem otwiera wybór.
4. Wybór kalendarza to `MakDialog` „Wybierz kalendarz Google”. Wiersz pokazuje nazwę kalendarza, a pod nią nazwę konta. Wybór jest jednokrotny. Pod listą stoi tekst pomocniczy „Nie widzisz kalendarza? Lista pokazuje kalendarze kont Google na tym telefonie, których jesteś właścicielem. Kalendarz utworzony na calendar.google.com pojawi się po synchronizacji konta w Androidzie.”. Pusta lista pokazuje „Brak kalendarzy Google na tym telefonie.”. Akcje to „Anuluj” i „Wybierz”, aktywne po zaznaczeniu. Jeśli istnieje `lastSent`, a użytkownik wybrał inny kalendarz, otwórz dialog „Usunąć zajęcia ze starego kalendarza?” z opisem „Kalendarz „{nazwa}” ma zajęcia dodane przez MAK.”, akcją „Zostaw w starym kalendarzu”, akcją „Usuń ze starego kalendarza” w kolorze błędu i akcją „Anuluj”.
5. Sekcja włączona ma wiersz `SettingsNavigationRow` z tytułem „Wybrany kalendarz”, wartością {nazwa kalendarza} i drugą linią {konto}. Wiersz otwiera wybór. Pod nim stoi tekst stanu „Zapisano w kalendarzu na telefonie {d MMMM} o {HH:mm}: {liczba} {wydarzenie|wydarzenia|wydarzeń}.” z odmianą przez `polishPlural` albo „Zajęcia nie zostały jeszcze wysłane.”. W trakcie pracy sekcja pokazuje wskaźnik postępu z opisem dla czytnika „Zapisywanie zajęć w kalendarzu”, a akcje są nieaktywne. Akcje `MakSecondaryAction` to „Wyślij zajęcia do kalendarza”, „Usuń zajęcia z kalendarza” i „Wyłącz Kalendarz Google”. „Wyślij zajęcia do kalendarza” jest nieaktywne bez zgody, przy niedostępnym kalendarzu i bez aktywnego semestru. Bez aktywnego semestru pod akcją stoi tekst pomocniczy „Wybierz aktywny semestr, aby wysłać zajęcia.”.
6. Komunikaty `MakNoteBanner` w sekcji włączonej stoją w tej kolejności i pojawiają się tylko wtedy, gdy dotyczą:
   - Brak zgody albo `PERMISSION_MISSING`: rola błędu, tytuł „Brak dostępu do kalendarza”, treść „Bez tej zgody MAK nie zapisze ani nie usunie zajęć.”, akcja „Otwórz ustawienia aplikacji”.
   - `CALENDAR_MISSING`: rola błędu, treść „Wybrany kalendarz nie jest już dostępny na tym telefonie. Wybierz inny.”, akcja „Wybierz kalendarz”.
   - `WRITE_FAILED`: rola błędu, treść „Nie udało się zapisać zajęć w kalendarzu. Spróbuj ponownie.”.
   - `unfinished` bez trwającej pracy: rola ostrzeżenia, treść „Wysyłanie nie zakończyło się. W kalendarzu mogą być podwójne zajęcia. Wyślij je ponownie.”.
   - `planChanged`: rola ostrzeżenia, tytuł „Plan zmienił się od ostatniego wysłania”, treść „Wyślij zajęcia ponownie, aby Kalendarz Google pokazywał aktualny plan.”.
   - Wyłączona synchronizacja konta: rola ostrzeżenia, treść „Synchronizacja kalendarza konta {konto} jest wyłączona w Androidzie. Zajęcia zostaną tylko na tym telefonie.”.

   `NO_SEMESTER` nie ma komunikatu. Pokazuje go tekst pomocniczy z punktu 5.
7. Dialogi:
   - „Usunąć zajęcia z kalendarza?” z opisem „Z kalendarza „{nazwa}” znikną wszystkie zajęcia dodane przez MAK, ze wszystkich semestrów. Plan w MAK się nie zmieni.” oraz akcjami „Anuluj” i „Usuń” w kolorze błędu.
   - „Wyłączyć Kalendarz Google?” z opisem „MAK przestanie zapisywać zajęcia w kalendarzu „{nazwa}”.” oraz akcjami „Anuluj”, „Wyłącz i zostaw zajęcia” i „Wyłącz i usuń zajęcia z kalendarza” w kolorze błędu. Bez zgody opis brzmi „MAK nie ma dostępu do kalendarza, więc zajęcia zostaną w kalendarzu „{nazwa}”.”, a akcje to „Anuluj” i „Wyłącz”.
8. Wiersz „Synchronizacja Google” w ustawieniach zachowuje obecną wartość i dostaje `details`. Przy braku zgody, problemie albo `unfinished` druga linia brzmi „Kalendarz Google wymaga działania”. W przeciwnym razie przy `planChanged` brzmi „Kalendarz Google: plan się zmienił”. W pozostałych przypadkach `details` jest `null`.
9. W `AboutScreen`, sekcja „Dane i prywatność”, zastąp zdanie o sieci tekstem: „Sieć służy do sprawdzania i pobierania aktualizacji z GitHuba. Plan trafia do sieci tylko po włączeniu synchronizacji Google albo Kalendarza Google. Synchronizacja zapisuje kopię planu w ukrytym folderze aplikacji na Twoim Dysku Google. Kalendarz Google dostaje zajęcia aktywnego semestru jako wydarzenia.”
10. Zaktualizuj dokumentację:
    - `FEATURES.md`, sekcja „Ustawienia i dane”: w punkcie „Synchronizacja Google” dopisz drugą linię podsumowania z punktu 8. Po akapitach o ustawieniach dodaj akapit o sekcji „Kalendarz Google” ze stanami, tekstami i dialogami z punktów 3 do 8. Zaktualizuj opis „Dane i prywatność” ekranu „O aplikacji”. W sekcji „Odbiór na urządzeniu” dodaj scenariusze z kroku 5.
    - `ARCHITECTURE.md`, sekcja 5: dopisz `GoogleCalendarViewModel` do ViewModeli w zakresie `MainActivity`.
    - `SYNC.md`, sekcja „Interfejs”: dopisz, że ekran ma też sekcję „Kalendarz Google”, niezależną od połączenia z Dyskiem.
    - `MAP.md`: dodaj wiersz „Jak działa Kalendarz Google?” z odnośnikami do `FEATURES.md` (sekcja „Ustawienia i dane”), `ARCHITECTURE.md` (sekcja 7) i `PRIVACY.md`.
    - `PRIVACY.md`: w „Najważniejsze” dopisz punkt „Jeśli włączysz Kalendarz Google, MAK zapisze zajęcia w kalendarzu na telefonie, a Android prześle je na Twoje konto Google.”. Po sekcji o synchronizacji dodaj sekcję „Opcjonalny Kalendarz Google” z treścią z punktu 11. Pierwsze zdanie z datą i wersją obowiązywania zmień dopiero przy wydaniu (krok 5).
11. Treść sekcji „Opcjonalny Kalendarz Google” w `PRIVACY.md`:

    Funkcja jest domyślnie wyłączona. Włączasz ją na ekranie „Synchronizacja Google”, wybierając kalendarz.

    **Uprawnienie.** MAK prosi Androida o dostęp do kalendarza. Android daje wtedy aplikacji odczyt i zapis wszystkich kalendarzy na telefonie. MAK odczytuje tylko listę Twoich kalendarzy Google i wydarzenia, które sam dodał do wybranego kalendarza. Rozpoznaje je po ostatniej linii opisu „Dodane przez MAK”.

    **Co trafia do Google.** Zajęcia aktywnego semestru bez kierunków ukrytych na telefonie: nazwa i typ, data i godziny, sala i budynek, prowadzący, grupa, kierunek oraz notatki do zajęć i do terminu. MAK zapisuje je w kalendarzu na telefonie, a Android przesyła je na Twoje konto Google. Google przechowuje je na zasadach swojej usługi. Każdy, komu udostępnisz ten kalendarz, zobaczy te dane, także notatki.

    **Co zostaje na telefonie.** Wybrany kalendarz (numer, nazwa i konto), czas i liczba ostatnio wysłanych wydarzeń oraz skrót wysłanego planu. Te dane są wyłączone z systemowej kopii zapasowej Androida.

    **Wyłączenie.** Wyłączenie pyta, czy usunąć zajęcia z kalendarza. Zgodę na dostęp do kalendarza możesz cofnąć w ustawieniach Androida.

Testy:

- `GoogleCalendarViewModelTest` (JVM): `planChanged` jest fałszem zaraz po wysłaniu i prawdą po zmianie sali, po ukryciu kierunku i po zmianie aktywnego semestru. Druga linia ustawień ma pierwszeństwo „wymaga działania”. Tekst stanu ma poprawną odmianę dla 1, 2 i 5 wydarzeń. „Wyślij zajęcia do kalendarza” jest nieaktywne bez semestru. Dialog zmiany kalendarza pojawia się tylko przy `lastSent`. Dialog wyłączenia ma dwa warianty: ze zgodą i bez niej. Trwała odmowa daje akcję ustawień aplikacji.
- `SyncScreenTest` przy 320 dp: sekcja wyłączona pokazuje radę i akcję, każdy komunikat ma właściwą akcję, dialogi wywołują właściwe akcje, a przyciski są nieaktywne w trakcie pracy.
- `SettingsScreenTest`: druga linia pozycji „Synchronizacja Google”.
- `AboutScreenTest`: nowy tekst, jeśli test sprawdza poprzedni.
- `KoinGraphTest`: graf z nowym ViewModelem.

Przypadki brzegowe: sekcja przy połączonym i niepołączonym Dysku, długie nazwy kalendarza i konta, tekst 200%, obrót ekranu z otwartym dialogiem, powrót z ustawień Androida po nadaniu zgody, cofnięcie zgody przy otwartym ekranie, brak aktywnego semestru, praca trwająca przy wejściu na ekran.

Weryfikacja:

1. Uruchom `gradlew.bat --offline :app:testDebugUnitTest --tests "dev.retza.mak.ui.settings.GoogleCalendarViewModelTest" --tests "dev.retza.mak.googlecalendar.*"`.
2. Uruchom `gradlew.bat --offline connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=dev.retza.mak.ui.settings.SyncScreenTest,dev.retza.mak.ui.settings.SettingsScreenTest,dev.retza.mak.ui.settings.AboutScreenTest,dev.retza.mak.di.KoinGraphTest"` na jednym AVD z 2048 MiB.
3. Wykonaj zrzuty ekranu „Synchronizacja Google” przed zmianą i po niej przy 320 dp w obu motywach oraz przy tekście 200%. Porównaj je z makietą z kroku 3. Wykonaj przegląd redukcyjny z `WORKFLOW.md`.
4. Uruchom `gradlew.bat --offline lintDebug` i `py scripts/check_map.py` (kod 0). Przejrzyj diff.

Kryterium zakończenia. Sekcja działa we wszystkich stanach z punktów 3 do 8 zgodnie z zaakceptowaną makietą. Testy przechodzą. Dokumentacja opisuje zachowanie i prywatność. Commit `feat: add google calendar section to the sync screen`.

## 5. Odbierz Kalendarz Google na telefonie z kontem Google (I-117)

Cel. Sprawdź funkcję na prawdziwym koncie Google. Emulator z kalendarzem lokalnym nie przesyła danych do Google, więc nie potwierdza synchronizacji, przypomnień ani pracy na dwóch telefonach.

Pliki do przeczytania: `FEATURES.md` (sekcja „Odbiór na urządzeniu”) i wiersz I-117 w `QUEUE.md`.

Pliki do zmiany: `docs/QUEUE.md`, `docs/LOG.md` i w razie potrzeby `docs/KNOWN_ISSUES.md`.

Zmiany w kolejności wykonania:

1. Na emulatorze z obrazem Google Play poproś użytkownika o zalogowanie konta testowego. Nie wpisuj hasła. Bez konta na emulatorze wykonaj scenariusze z użytkownikiem na jego telefonie.
2. Wykonaj scenariusze:
   1. Wybór kalendarza: zgoda Androida, lista tylko własnych kalendarzy Google, konto przy każdej pozycji.
   2. Wysłanie: wydarzenia w aplikacji Kalendarz Google i po synchronizacji na calendar.google.com, z tytułem, miejscem, opisem i znacznikiem.
   3. Przypomnienia: sprawdź, czy nowe wydarzenia mają domyślne powiadomienia kalendarza. Jeśli mają, zapisz to w `LOG.md` i zapytaj użytkownika o radę w sekcji, np. o wyłączeniu domyślnych powiadomień w nowym kalendarzu.
   4. Zmiana planu: odwołaj termin i sprawdź komunikat w sekcji i w ustawieniach. Wyślij zajęcia ponownie. Odwołany termin znika, a wydarzenia nie są podwójne.
   5. Edycja opisu wydarzenia na calendar.google.com: sprawdź, czy kolejne wysłanie nadal rozpoznaje znacznik. Jeśli nie, zapisz problem w `KNOWN_ISSUES.md`.
   6. Przerwanie: zatrzymaj aplikację w ustawieniach Androida podczas wysyłania. Po powrocie sprawdź komunikat albo ponowioną pracę. Po kolejnym wysłaniu wydarzenia nie są podwójne.
   7. Cofnięcie zgody w ustawieniach Androida: komunikat „Brak dostępu do kalendarza” i wariant dialogu wyłączenia bez zgody.
   8. Wyłączona synchronizacja kalendarza konta: ostrzeżenie w sekcji.
   9. „Usuń zajęcia z kalendarza” oraz „Wyłącz i usuń zajęcia z kalendarza”: znikają tylko wydarzenia MAK, a własne wydarzenia zostają.
   10. Dwa telefony z tym samym kontem, jeśli są dostępne: wysłanie z drugiego telefonu po synchronizacji zastępuje wydarzenia bez duplikatów.
3. Zapisz wynik w wierszu I-117 w `QUEUE.md`. Niewykonane scenariusze wpisz jako pozostały odbiór. Przed wydaniem ustaw datę i wersję w pierwszym zdaniu `PRIVACY.md` i przygotuj notatkę wydania do akceptacji użytkownika.

Testy: brak nowych.

Przypadki brzegowe: konto uczelniane Google Workspace, które może domyślnie pokazywać szczegóły wydarzeń w domenie, oraz kilka kont Google na telefonie.

Weryfikacja: każdy scenariusz z punktu 2 ma w `QUEUE.md` datę, urządzenie i wynik.

Kryterium zakończenia. Scenariusze 1 do 9 przeszły na prawdziwym koncie albo mają wpis w `KNOWN_ISSUES.md` z decyzją użytkownika. Status I-117 zmienia się na `gotowe` dopiero po tym odbiorze. Commit `docs: record google calendar acceptance` powstaje tylko przy zmianie dokumentów.
