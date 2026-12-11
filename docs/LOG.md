# MAK - log projektu

Najnowsze wpisy są u góry. Czytaj kilka ostatnich przy rozpoczynaniu pracy. Trwałe reguły są w `PRODUCT.md`, `DOMAIN.md`, `FEATURES.md`, `ARCHITECTURE.md` i `STACK.md`. Archiwum jest zapisem historii, nie źródłem bieżącego statusu.

## 2026-12-11: Kalendarz Google (I-117)

- Decyzja użytkownika: opcjonalna, domyślnie wyłączona funkcja zapisuje zajęcia aktywnego semestru jako wydarzenia w wybranym kalendarzu Google na telefonie przez `CalendarContract`. Android przesyła je na konto Google, więc MAK nie potrzebuje nowego zakresu OAuth ani własnego połączenia z siecią. Odrzucone: plik `.ics`, bo aplikacja Kalendarz Google na Androidzie go nie importuje, oraz Google Calendar API, także z zakresem `calendar.app.created`, bo wymaga sieci, nowego zakresu OAuth i prawdopodobnie weryfikacji przez Google.
- Decyzja użytkownika: każde zajęcia to osobne wydarzenie. Tytuł to nazwa i typ zajęć, np. „Analiza matematyczna, ćwiczenia”. Miejsce to sala i budynek. Opis podaje prowadzącego, grupę, kierunek, notatkę do zajęć i notatkę do terminu. Okienka to brak wydarzeń. Odrzucone: jedno wydarzenie „Zajęcia” na dzień z okienkami w opisie.
- Decyzja użytkownika: MAK wysyła cały semestr, bez kierunków ukrytych na telefonie i bez odwołanych terminów. Aktualizacja jest tylko ręczna, a kolejne wysłanie zastępuje poprzednią wersję.
- Decyzja użytkownika: sekcja „Kalendarz Google” leży na ekranie „Synchronizacja Google”, bez osobnej pozycji w ustawieniach. Ma radę o osobnym kalendarzu, akcję „Usuń zajęcia z kalendarza”, która usuwa zajęcia MAK ze wszystkich semestrów w wybranym kalendarzu, i pytanie o usunięcie zajęć przy wyłączeniu. Lista pokazuje tylko kalendarze kont Google. Komunikat o zmianie planu od ostatniego wysłania stoi w sekcji i w drugiej linii pozycji „Synchronizacja Google” w ustawieniach.
- Decyzja użytkownika: MAK rozpoznaje swoje wydarzenia po znaczniku w ostatniej linii opisu, bo identyfikatory wydarzeń należą do jednego telefonu. Wydarzenie, z którego użytkownik usunie znacznik, zostaje nietknięte.
- Projekt zrecenzował 2026-12-11 agent na modelu Opus. Agent nadrzędny przedstawił użytkownikowi przyjęte poprawki, a użytkownik zlecił zaplanowanie funkcji razem z nimi:
  - znacznik niesie numer semestru, a wysłanie usuwa wydarzenia po tym numerze, nie od daty,
  - szukanie i usuwanie działa tylko w wybranym kalendarzu,
  - lista pokazuje tylko kalendarze, których użytkownik jest właścicielem, z nazwą konta,
  - wybór kalendarza i stan wysłania leżą w `noBackupFilesDir`, a przed każdym wysłaniem MAK sprawdza, czy kalendarz jest ten sam,
  - MAK najpierw dodaje nowe wydarzenia, a potem usuwa stare, więc przerwanie daje duplikaty zamiast pustego kalendarza,
  - zapytania pomijają wydarzenia oznaczone do usunięcia,
  - ekran mówi „Zapisano w kalendarzu na telefonie” i ostrzega o wyłączonej synchronizacji kalendarza konta,
  - stan bez uprawnienia ma własny komunikat,
  - opis zawiera grupę i dopisek o przeniesieniu terminu.
- Odrzucone po recenzji: wysyłanie tylko od dzisiaj, bo zostaje cały semestr, oraz wymóg aktualnego planu z Dysku przed wysłaniem, bo obowiązuje ostatnie wysłanie, a nieaktualność pokazuje komunikat o zmianie planu.
- Decyzja użytkownika: odbiór na telefonie sprawdzi, czy Google dodaje do nowych wydarzeń domyślne przypomnienia kalendarza.
- Decyzja użytkownika: plan I-117 trafia do pull requesta gałęzi `task/I-113-update-install-and-notifications`, a implementacja powstanie na osobnej gałęzi od `origin/main`. Agent nadrzędny zastąpił w `PLAN.md` wykonane kroki I-113, I-116 i I-114 planem I-117, bo plan ma najwyżej pięć kroków. Odbiór tamtych zadań pozostaje w `QUEUE.md`.

## 2026-11-22: Powiadomienia o dostępnej aktualizacji (I-116)

- Decyzja użytkownika z 2026-11-22. Powiadomienie pojawia się raz na wersję i po dotknięciu otwiera ekran „Aktualizacja”. Aplikacja korzysta z obecnego automatycznego sprawdzania przy uruchomieniu.
- Wykonanie przez Lunę na zlecenie użytkownika. Zapis `versionCode` po publikacji w `UpdatePreferences`. Osobny kanał „Aktualizacje aplikacji” i dotknięcie obsługiwane w `MainActivity`. Gdy brakuje informacji o wydaniu, ekran odczytuje je z istniejącego źródła aktualizacji.
- Test `UpdateAvailabilityNotifierTest` na `Medium_Phone_2` sprawdził publikację systemową, wersję zapamiętaną w DataStore, powiadomienie o nowszej wersji i otwarcie „Aktualizacji” przed uruchomieniem aktywności oraz gdy już działała. Ręcznie sprawdzono wydanie 0.5.0 z GitHub Releases, otwarcie jego szczegółów po zakończeniu procesu i brak drugiego powiadomienia przy kolejnym starcie.
- Przeszło 29 filtrowanych testów JVM oraz `lintDebug`. Lint zgłosił dotychczasowe ostrzeżenie `UseKtx` w `MakTodayWidget.kt`. Odbiór podpisanego wydania na telefonie pozostaje otwarty.

## 2026-11-22: Ponowienie anulowanej instalacji (I-113)

- Zlecenie użytkownika z 2026-11-15 obejmowało zaplanowanie zachowania pobranego APK. Plan przyjął limit 180 sekund od anulowania i ponowienie w czasie życia `UpdateViewModel`.
- Wykonanie przez Lunę na zlecenie użytkownika. Plik pozostaje po anulowaniu. Ponowienie sprawdza wersję, sumę SHA-256 i termin przed uruchomieniem instalatora. Po upływie limitu lub utracie pliku ekran oferuje ponowne pobranie.
- Na `Medium_Phone_2` (Android 16, 2048 MiB RAM) agent nadrzędny przyznał zgodę w ustawieniach Androida, anulował instalację zgodnie podpisanego APK debug i ponownie otworzył systemowy instalator offline. Po następnym anulowaniu i 180 sekundach pojawiło się „Pobierz ponownie”. Osobny przebieg potwierdził zmianę wersji z 1 na 2 i usunięcie APK przez odbiornik instalatora. Zrzuty w obu motywach przy 320 dp są w `build/qa-i113/screens`.
- Przeszły filtrowane testy JVM, `UpdateScreenTest` na emulatorze oraz próby sprzątania osieroconych plików, obszaru dotyku i focusu klawiatury przy tekście 200%. Odbiór podpisanego wydania na telefonie pozostaje otwarty.

## 2026-11-22: Edycja serii i kierunki w kolejnym semestrze (I-114, I-115)

- Decyzja użytkownika: edycja od wybranej daty zachowuje wcześniejsze wystąpienia. Edycja całej serii jest osobną opcją.
- Decyzja użytkownika: ponowne użycie kierunków przy tworzeniu kolejnego semestru ma być łatwo dostępne.
- Wariant wejścia do edycji od daty, czyli dialog „Zakres edycji” w szczegółach terminu, użytkownik przyjął, zlecając wykonanie I-114 (`PLAN.md`, krok 3). Wariant dla I-115 czeka na akceptację i jest zapisany w `QUEUE.md`.

## 2026-11-11: Trwające zajęcia gradientem koloru kierunku (I-112)

- Decyzja użytkownika: trwające zajęcia na „Dzisiaj”, listach wybranego dnia „Planu” i w widgecie mają gradient koloru kierunku oraz tekst „Teraz”. Użytkownik zaakceptował makietę `gradient-kierunku.html`. Zmiana zastępuje wcześniejszą propozycję „Następne” w widgecie i dopuszcza gradient jako wyjątek od jego zakazu. Wykonanie nie dodaje alarmów początku ani końca zajęć ani odświeżania widgetu co minutę.
- Wykonanie przez Lunę na zlecenie użytkownika: wspólna reguła czasu wystąpienia, odświeżanie minutowe wyłącznie dla widocznych ekranów oraz gradient na kartach i wierszu widgetu. Ręczny odbiór agenta nadrzędnego na emulatorze `Medium_Phone_A12`, 320 dp: jasny i ciemny motyw, ekran „Dzisiaj”, lista „Planu”, launcher widget, naturalna granica minuty i skala tekstu 200%. Zrzuty są w `build/release_qa/i112-after-*`.
- Użytkownik odrzucił dodatkowy opis przełącznika i zlecił użyć samej nazwy „Pokazuj jutrzejszy plan wieczorem”.
- Decyzja użytkownika z 2026-11-12: widget odświeża się na początku i końcu dzisiejszych zajęć, bo przy odświeżaniu co godzinę „Teraz” mogło się spóźniać do godziny. Zastępuje to zakaz alarmów początku i końca zajęć z pierwszego punktu. Wykonuje to istniejący pojedynczy przybliżony alarm bez wybudzania (`nextCurrentStateChange`), bez serwisu i odświeżania co minutę. Odrzucone: zostawienie przybliżonego „Teraz” i usunięcie „Teraz” z widgetu. Użytkownik zostawił też widok bez oznaczania następnych zajęć i zatwierdził notatki wydania.
- Decyzja użytkownika z 2026-11-12: wydanie ma numer 0.5.0 zamiast 0.4.1, bo dodaje nowe funkcje (plan na jutro, wyróżnienie trwających zajęć) i zmienia zachowanie widgetu. Zastępuje to numer z wpisu z 2026-11-11; treść notatek się nie zmienia.

## 2026-11-11: Plan na jutro po przeglądzie i przygotowanie 0.4.1

- Decyzja użytkownika z 2026-11-11: odwołane zajęcia nie wyznaczają końca ostatnich zajęć, a widget odświeża się także o północy.
- Wykonanie przez agenta na zlecenie użytkownika: alarm widgetu jest ustawiany ponownie po restarcie telefonu, zmianie czasu i aktualizacji aplikacji; działająca sesja Glance przelicza plan po zmianie czasu; parametr `onShowTomorrowChanged` nie ma domyślnego wywołania.
- Weryfikacja na późniejsze polecenie użytkownika z 2026-11-11: 703 testy JVM, 225 testów Android na emulatorze `Medium_Phone_A12` (Android 12, 2048 MiB RAM), `lintDebug`, 10 testów skryptu dokumentacji i kontrola mapy przeszły. Pierwszy przebieg testów Android przerwano z powodu uśpionego ekranu emulatora; cały przebieg po wybudzeniu przeszedł.
- Ręczny odbiór I-111 na emulatorze `Medium_Phone_A12` (Android 12, 2048 MiB RAM): po ostatnich zajęciach kończących się o 10:30 ekran po powrocie i widget pokazują jutro od 12:30; pusty dzień przełącza się o 18:00; podsumowanie liczy jutrzejsze zajęcia; puste jutro pokazuje „Jutro bez zajęć”; wyłączenie i ponowne włączenie ustawienia odświeża oba widoki. Widget sam przełączył się alarmem po zajęciach, po 18:00 i po północy; po północy usunął „Jutro” i przywrócił etykietę „Następne”. Po restarcie przy rzeczywistym czasie oraz po ponownej instalacji debug APK widget i alarm wróciły bez otwierania aplikacji. Zrzuty z odbioru są lokalnie w `build/release_qa/`. Zegar i automatyczne ustawianie czasu emulatora przywrócono. Pozostaje potwierdzenie na telefonie użytkownika i odbiór aktualizacji podpisanego wydania.
- Decyzja użytkownika z 2026-11-11: następne wydanie ma numer 0.4.1. Użytkownik zatwierdził tekst notatek o planie na jutro i trybie wpisywania daty w niskim oknie; wpis dodano do `app/src/main/assets/release_notes.json`. Wydania jeszcze nie opublikowano.
- Przygotowanie 0.4.1: `assembleDebug` z `makVersionName=0.4.1` i `makVersionCode=401`, pięć testów `ReleaseHistoryTest` po zmianie notatek, `check_map.py` i `git diff --check` przeszły. Wyróżnienie trwających zajęć pozostaje propozycją w `QUEUE.md`; użytkownik zlecił wariant do obejrzenia przed implementacją.

## 2026-10-30: Przegląd testów

- Wykonanie na zlecenie użytkownika: przegląd testów według zasady z 2026-09-29 (`STACK.md`, sekcja 5). Usunięte albo połączone powtórzenia: progi i bloki w `GapCounterTest` (`countGaps` to liczba wyników `findGaps`), przerwa dłuższa od minimum w `CollisionDetectorTest`, początek tygodnia w `WeekCalculatorTest`, próg okienka w `TodayViewModelTest` i ukryte kierunki w `WidgetPlanLoaderTest` (sprawdza je `ActivePlanProviderTest`), trzy testy znaczników kalendarza i dwa testy przywracania terminu bez zmiany.
- `TodayViewModelTest.todayStateMapsActiveSemesterPlan` liczy teraz jedno okienko, więc zostaje test połączenia liczby okienek z ekranem.
- Nowe przypadki JVM: krótkie zajęcia w środku dłuższych nie kończą bloku przed okienkiem, korekta innego kalendarza nie zmienia tygodnia, zajęcia z tygodnia A przeniesione do tygodnia B są w dniu docelowym, przeniesienie z dnia, w którym zajęć już nie ma, jest pomijane, a przełączenie na plan jutra liczy się od zajęć kończących się najpóźniej.
- `RoomPersistenceTest` (39 testów, wcześniej 31): pełny plan `RoomTestPlan` po ponownym otwarciu bazy, kaskady usunięcia semestru i kierunku w semestrze, jeden aktywny semestr, zastąpienie korekty tygodnia, notatki i zmiany terminu o tym samym kluczu, kaskada usunięcia zajęć, odrzucenie zapisu w cudzym semestrze oraz kopia dni wolnych przy oddzieleniu kalendarza. Bez testów asercji repozytorium, których nie da się wywołać z formularza (para godzin zmiany terminu, sprawdzana przez `validateOccurrenceDraft`), i bez powtórzenia odczytu, który pokrywa test pełnego planu. Nowe testy są w tej klasie, bo zadanie `room-tests` uruchamia tylko dwie klasy (I-106).
- Drugi przebieg z 2026-10-31: `RoomPersistenceTest` używa bazy w pamięci, a bazy w pliku tylko w teście ponownego otwarcia; `replaceAllDataSwapsWholeBackup` zastąpił węższy `replaceAllLeavesNothingOfThePreviousPlan`. Połączone testy tej samej ścieżki: zapis zajęć z komunikatem w `ClassEditViewModelTest`, notatka do terminu z komunikatami w `OccurrenceViewModelTest` i trzy testy głównego przełącznika powiadomień w `SettingsPreferencesTest`; `SettingsViewModelTest` nie przepisuje już list opcji. Testy Compose sprawdzają głównie układ przy 320 dp, role i dostępność, więc zostały bez zmian.

## 2026-10-30: Lint i testy Room w CI, krótsze wiersze kolejki, emulator na dwóch komputerach

- Wykonanie na zlecenie użytkownika (I-105, I-106, decyzje użytkownika z 2026-10-20): `checks.yml` uruchamia `lintDebug` z bazą `app/lint-baseline.xml` (12 ostrzeżeń w chwili utworzenia), a zadanie `room-tests` uruchamia `RoomMigrationTest` i `RoomPersistenceTest` na emulatorze tylko przy zmianach w `data/` i `app/schemas/`. Opis w `STACK.md`, sekcje 5 i 7.
- Wykonanie na zlecenie użytkownika (I-108): otwarte wiersze `QUEUE.md` skrócone do zadania, kryterium, źródła decyzji, nazw klas i testów oraz tego, co pozostało do odbioru; zasada w `WORKFLOW.md`.
- Decyzja użytkownika z 2026-10-30: użytkownik pracuje na dwóch komputerach z różnymi emulatorami, więc `STACK.md` nie wskazuje jednego stałego AVD; agent używa AVD telefonu dostępnego na danym komputerze, z 2048 MiB, i podaje jego nazwę w raporcie.
- Decyzja użytkownika z 2026-10-30 (I-44): w oknie niższym niż 560 dp wybór daty otwiera się w trybie wpisywania, bo kalendarz Material traci w nim pierwszy tydzień miesiąca; kalendarz zostaje dostępny ikoną w dialogu. Odrzucone: poprawianie układu samego kalendarza (duży nakład przy rzadkim przypadku).
- Wykonanie na zlecenie użytkownika (I-107): `MakComponents.kt` podzielony na nawigację, dialogi, kartę zajęć i przyciski akcji, bez zmiany kodu.
- Fakty z 2026-10-30: aplikacja jest opublikowana w Google Auth Platform (potwierdzenie użytkownika), a notatka o aktualizacji wszystkich telefonów weszła do wydania 0.4.0.

## 2026-10-21: Plan na jutro wieczorem (I-111) i zakres następnej gałęzi

- Decyzja użytkownika z 2026-10-21: 2 godziny po końcu ostatnich zajęć, a w dniu bez zajęć o 18:00, ekran „Dzisiaj” i widget pokazują następny dzień kalendarzowy. Gdy jutro nie ma zajęć, widać „Jutro bez zajęć”; karta podsumowania liczy pokazany dzień; przełącznik „Plan na jutro wieczorem” w sekcji „Wygląd”, domyślnie włączony. Odrzucone: przełączenie o stałej godzinie, godzina do wyboru w ustawieniach, opóźnienie do wyboru (1 h albo 2 h), najbliższy dzień z zajęciami zamiast jutra, karta bez liczb, funkcja bez możliwości wyłączenia.
- Szczegóły zaproponowane przez agenta i potwierdzone przez użytkownika 2026-10-21: tytuł „Jutro, {dzień}, {data}”, nagłówki „Twój plan na jutro” i „Jutro bez zajęć”, brak przełączenia po zajęciach kończących się o 22:00 lub później, dzień wolny bez zajęć jak dzień bez zajęć, przybliżony alarm widgetu.
- Ustawienie jest polem `PlanDisplaySettings` zapisanym tylko na telefonie, więc dociera do „Dzisiaj” i widgetu tą samą drogą co próg okienka i ukryte kierunki, a jego zmiana odświeża widget.
- Decyzja użytkownika z 2026-10-21: gałąź `task/I-111-tomorrow-plan-and-ci` obejmuje I-111, I-109, I-105, I-106 i I-108; plan dla słabszych agentów w `PLAN.md`.

## 2026-10-20: Odbiór na emulatorze i trzy poprawki po nim

- Fakty: Odbiór na emulatorze `Medium_Phone_2` z 2026-10-20 (I-44 do I-47, I-81, I-82, I-95 do I-98, I-104, O-04, O-08) wykazał: pole „Dzień tygodnia” wymagane przy zajęciach jednorazowych, ale pomijane przy zapisie; widget bez informacji o dniu wolnym, gdy w tym dniu są terminy jednorazowe; ikonę powiadomień widoczną jako pełne koło, bo `ic_launcher_foreground` jest kolorowa i nieprzezroczysta; brak pierwszego tygodnia miesiąca w wyborze daty w niskim oknie (otwarte w `KNOWN_ISSUES.md`).
- Decyzja użytkownika z 2026-10-20: przy „Jednorazowo” formularz ukrywa „Dzień tygodnia”, a dzień wynika z daty; powrót do zajęć cyklicznych ustawia dzień z daty. Odrzucone: wyszarzone pole, bo zajmuje miejsce i może pokazywać dzień niezgodny z datą.
- Decyzja użytkownika z 2026-10-20 (po pierwszej wersji): „Data zajęć” zajmuje miejsce dnia tygodnia, nad godzinami, zamiast stać pod „Powtarzaniem”.
- Decyzja użytkownika z 2026-10-20: „Egzamin” i „Zaliczenie” są na liście typów zawsze i oznaczają zajęcia jednorazowe, więc przy nich formularz ukrywa pole „Powtarzanie”; wybór innego typu przywraca to pole z wcześniejszym powtarzaniem. Zmienia decyzję z 2026-10-19, według której te typy były tylko przy „Jednorazowo”. Odrzucone: widoczne pole przełączane na „Jednorazowo” z przywracaniem typu przy ręcznej zmianie powtarzania (wdrożone i zastąpione tego samego dnia, bo pole bez wyboru tylko myliło), zablokowane pole „Powtarzanie” i sam błąd przy zapisie.
- Decyzja użytkownika z 2026-10-20: widget w dniu wolnym z terminami pokazuje nad nimi wiersz „Dzień wolny: {nazwa, do daty}”, jak baner w „Planie”.
- Decyzja użytkownika z 2026-10-20: mała ikona powiadomień to jednobarwny mak `ic_notification` z kształtu `ic_launcher_monochrome`, przycięty do kwiatu, z szerszymi przerwami między płatkami i wokół środka, z kolorem `mak_poppy`.
- Wykonanie (agent na zlecenie użytkownika): `ClassEditViewModel.selectType` pamięta powtarzanie sprzed egzaminu w `SavedStateHandle`; testy JVM `ClassEditViewModelTest` (41), `WidgetPresenterTest` (12) i `MakTodayWidgetCompositionTest` (4), test Compose `ClassEditScreenTest` (6) na emulatorze; przełączanie sprawdzone ręcznie na emulatorze; zrzuty ikony i widgetu z emulatora.

## 2026-10-19: Egzamin i zaliczenie jako typy zajęć jednorazowych (I-104)

- Decyzja użytkownika z 2026-10-19: formularz zajęć ma typy „Egzamin” i „Zaliczenie” przed „Inne”, tylko przy powtarzaniu „Jednorazowo”. Kolokwia na zajęciach i terminy projektów użytkownik wpisuje w notatki do terminu.
- Odrzucone: oznaczanie terminu jako sprawdzianu z własnym znacznikiem w kalendarzu oraz osobne terminy projektów z listą na „Dzisiaj” i przypomnieniami, bo wymagają nowych tabel, migracji, nowej wersji eksportu i zmian w synchronizacji, a terminy projektów wykraczają poza `PRODUCT.md` (zadania domowe poza zakresem).
- Wykonanie (agent na zlecenie użytkownika): typ zostaje zwykłym tekstem, więc zmiana nie dotyka bazy, eksportu ani synchronizacji. Zapis zajęć cyklicznych z typem „Egzamin” albo „Zaliczenie”, na przykład po zmianie powtarzania, pokazuje błąd przy polu „Typ”.

## 2026-10-14: Poprawki po przeglądzie aplikacji na emulatorze (I-99 do I-103)

- Fakty: Przegląd scenariuszy na emulatorze z 2026-10-13 wykazał pętlę nawigacji między „Ustawieniami” a kreatorem semestru, zapis korekty tygodnia A/B poza zakresem kalendarza, drugi dzień wolny w dniu, który już jest wolny, łamanie dat w polach „Od” i „Do” dialogu dni wolnych, przyjmowanie przez import niepoprawnego koloru kierunku, brak liczby dni wolnych w podsumowaniu importu i niewidoczną notatkę zmiany terminu w danych demonstracyjnych. Wybór godziny pozwala ustawić każdą minutę; na emulatorze nie dało się tego sprawdzić przez `adb`.
- Decyzja użytkownika z 2026-10-14: kalendarz „Planu” oznacza odwołany termin krzyżykiem w kolorze kierunku, zawsze, także bez „Pokaż odwołane”; legenda ma pozycję „Odwołany termin”. Odrzucone: przekreślone kółko i oznaczenie tylko przy „Pokaż odwołane”.
- Decyzja użytkownika z 2026-10-14: termin zmieniony albo przeniesiony można odwołać. Odwołanie zastępuje zmianę, poprzedzone dialogiem, który o tym uprzedza; „Przywróć termin” przywraca wtedy termin z planu, a notatka do terminu zostaje. Odrzucone: zachowanie zmiany pod odwołaniem, bo wymaga zmian w `ScheduleResolver`, imporcie i porównaniu synchronizacji.
- Decyzja użytkownika z 2026-10-14: „Przywróć termin” pyta o potwierdzenie, a dialog usunięcia semestru podaje jego nazwę.
- Decyzja użytkownika z 2026-10-14: wyjście z formularza zajęć i zamknięcie dialogu „Edytuj ten termin” bez zapisu poprzedza dialog „Odrzucić zmiany?”, tylko gdy któreś pole po pominięciu spacji na początku i końcu różni się od stanu z chwili otwarcia. „Anuluj” w dialogu „Edytuj ten termin” zamyka go bez pytania.
- Decyzja użytkownika z 2026-10-14: pusty dzień przy filtrze „Wszystkie” pokazuje „Brak zajęć w tym dniu.”, a przy wybranym kierunku „Brak zajęć w tym dniu dla wybranego kierunku.”.
- Decyzja użytkownika z 2026-10-14: pola „Od” i „Do” w dialogu dni wolnych stoją obok siebie, gdy każde mieści datę w jednej linii, a w węższym dialogu jedno pod drugim. Odrzucone: zawsze jedno pod drugim.
- Wykonanie (agent na zlecenie użytkownika): agent rozstrzygnął pozostałe poprawki według celu istniejących reguł: kreator wraca do ekranu ustawień, z którego go otwarto; korekta tygodnia mieści się w zakresie kalendarza, a poza nim wiersz tygodnia nie jest akcją; „Oznacz jako wolny” znika w dniu, który już jest wolny; import odrzuca kolor kierunku spoza formatu `#RRGGBB`. Plan poprawek jest w `PLAN.md`.

## 2026-10-12: Poprawki dni wolnych po pierwszym odbiorze (I-81, I-82)

- Decyzja użytkownika z 2026-10-12: pole „Po przerwie zacznij od tygodnia” jest dostępne dla każdego zakresu dni wolnych, także jednego dnia. Zastępuje decyzję z 2026-10-11 o wymogu pełnego tygodnia od poniedziałku do piątku.
- Decyzja użytkownika z 2026-10-12: w dialogu „Święta ustawowe” Wigilia, oba dni Bożego Narodzenia i Nowy Rok są jedną pozycją „Przerwa świąteczna” od 24 grudnia do 2 stycznia, przycinaną do semestru.
- Decyzja użytkownika z 2026-10-12: `DateRangePicker` z Material 3 zostaje z pionowym przewijaniem miesięcy; poprawiamy tylko tytuł i nagłówek, które łamały się w dialogu. Odrzucone: zamiana na dwa zwykłe kalendarze.
- Decyzja użytkownika z 2026-10-12: tekst o konfiguracji semestru na ekranie „Semestry” jest tekstem pomocniczym pod polem „Aktywny semestr”, nie kartą, bo karta z samym opisem nie występuje nigdzie indziej.

## 2026-10-11: Dni wolne, decyzje przed implementacją (I-81, I-82)

- Decyzja użytkownika z 2026-10-11: wygląd dni wolnych według makiet ze strony „Dni wolne (I-81, I-82)” w artefakcie „MAK: dni wolne”, bez poprawek.
- Decyzja użytkownika z 2026-10-11: termin przeniesiony z dnia wolnego na inny dzień zostaje, bo to odrabianie; pomijany jest termin, który bez przeniesienia odbyłby się w dniu wolnym, także ze zmienioną godziną lub salą. Odrzucone: pomijanie każdego terminu, którego pierwotna data jest dniem wolnym.
- Decyzja użytkownika z 2026-10-11: zakresy o tej samej nazwie i datach w kilku kalendarzach są jedną kartą na ekranie „Dni wolne”; edycja i usuwanie dotyczą całej karty. Odrzucone: osobna karta dla każdego kalendarza.
- Decyzja użytkownika z 2026-10-11: pole „Po przerwie zacznij od tygodnia” pojawia się, gdy zakres obejmuje co najmniej jeden pełny tydzień od poniedziałku do piątku. Odrzucone: wymóg pełnego tygodnia od poniedziałku do niedzieli.
- Wykonanie (agent na zlecenie użytkownika): dni wolne są tabelą `free_days` z kluczem kalendarza, jak korekty tygodni; format eksportu ma wersję 4 z polem `freeDays` w semestrze, a import przyjmuje wersje 2, 3 i 4. Dialog dni wolnych ma jeden ViewModel edytora używany przez „Plan” i ekran „Dni wolne”.

## 2026-10-11: Archiwum zakończonych zadań i porządki w dokumentacji

- Fakty: `QUEUE.md` miał 90 KB, z czego 76 KB to 91 zakończonych zadań, które agent przewijał przy każdym zadaniu. `PLAN.md` zawierał wyłącznie zrobione kroki, a `ARCHITECTURE.md` i `FEATURES.md` opisywały jako otwarte rzeczy już rozstrzygnięte.
- Decyzja użytkownika z 2026-10-11: zakończone zadania trafiają do `docs/queue_archive/` (plik na rok), a `QUEUE.md` zawiera tylko zadania otwarte i pomysły. Otwarte zadanie nie zależy od zakończonego; taka zależność jest spełniona i ma wartość `brak`.
- Decyzja użytkownika z 2026-10-11: usunięte są plik audytu `docs/audit_09102026.md` (wszystkie jego zadania są zamknięte, plik jest w historii repozytorium) i instrukcja recenzji dla Cursora `.cursor/skills/mak-code-review/SKILL.md`, bo zasady pracy agentów są tylko w `AGENTS.md`. `PLAN.md` jest pusty do czasu rozpisania kolejnego zadania, a z `ARCHITECTURE.md` (sekcje 10 i 11) i z listy odbioru w `FEATURES.md` zniknęły pozycje zamknięte.

## 2026-10-11: Dodawanie kierunków na ekranie „Kierunki” (I-95)

- Fakty: Po kreatorze kierunek dało się dodać tylko w konfiguracji semestru, czego użytkownik nie znalazł. Karta semestru pokazywała jedno długie zdanie bez roku, a podsumowanie powiadomień wyglądało tak samo bez względu na włączone rodzaje.
- Decyzja użytkownika z 2026-10-11: ekran „Kierunki” w ustawieniach ma „Dodaj kierunek” z nazwą i kolorem; nowy kierunek trafia od razu do aktywnego semestru i dostaje jego wspólny kalendarz, a bez aktywnego semestru powstaje bez przypisania.
- Decyzja użytkownika z 2026-10-11: ekran „Dodaj kierunek” w konfiguracji semestru zostaje bez zmian zachowania, ale traci teksty „Nazwa i kolor istniejącego kierunku są wspólne dla wszystkich semestrów.” i „Powstanie kopia dat, rytmu i korekt wybranego kalendarza.”.
- Odrzucone: lista kierunków semestru z checkboxami zamiast formularza „Dodaj kierunek”, bo checkboxy miałyby na dwóch ekranach „Kierunki” dwa różne znaczenia.
- Decyzja użytkownika z 2026-10-11: znikają opisy powtarzające interfejs na ekranach „Semestr” i „Korekty tygodni”.
- Decyzja użytkownika z 2026-10-11: plan wykonuje się na jednej gałęzi od `main` po scaleniu I-79.
- Decyzja użytkownika z 2026-10-11 (I-96): karta semestru w wariancie C z artefaktu „MAK: semestr i powiadomienia”, czyli wiersze z ikonami zamiast jednego zdania; daty z rokiem, a przy tym samym roku obu końców rok raz; aktywny semestr na górze, pozostałe od najnowszego.
- Decyzja użytkownika z 2026-10-11 (I-97): ekran „Powiadomienia” zawsze pokazuje wszystkie rodzaje; główny przełącznik włącza albo wyłącza wszystkie naraz i jest włączony, gdy włączony jest co najmniej jeden rodzaj. Wiersz w ustawieniach nazywa się „Powiadomienia” i pokazuje „Wszystkie włączone”, „Włączone: 1 z 2” albo „Wyłączone”, bez godziny i wyprzedzenia. Odrzucone: warianty A i C podsumowania z artefaktu, bo przy kolejnych rodzajach stają się nieczytelne.
- Decyzja użytkownika z 2026-10-11 (I-97): ekran „Powiadomienia” w wariancie C z artefaktu, czyli przełącznik „Wszystkie powiadomienia”, sekcje tematów i wiersze rodzajów z przełącznikiem i wartością pod nazwą, która otwiera dialog wyboru. Odrzucone: wariant A (pola wyboru pod każdym rodzajem) i B (grupowanie według pory ze wspólną godziną i wyprzedzeniem).
- Decyzja użytkownika z 2026-10-11 (I-98): nowe powiadomienia o okienkach „Dzień wcześniej” i „Przed zajęciami”, jak przy kolizjach, z własną godziną i wyprzedzeniem. Powiadomienie przed zajęciami przychodzi przed zajęciami, po których zaczyna się okienko, na przykład „Okienko 10:30-12:00 po zajęciach: Analiza danych”. Użytkownik 2026-10-11 zmienił pierwotny tekst „Po Analizie masz okienko 10:30-12:00”, bo aplikacja nie odmienia nazw zajęć.

## 2026-10-11: Zakres poprawek po przeglądzie zmian z audytu (I-91 do I-94)

- Fakty: Przegląd zmian z audytu z 2026-10-11 dał zadania I-91 do I-94. Agent ocenił każdy punkt w kodzie i rozpisał w `PLAN.md` tylko te, które naprawiają błąd albo usuwają zbędną pracę lub kopię reguły.
- Decyzja użytkownika z 2026-10-11: odrzucone są I-93 w całości, I-91 punkt 5, I-92 punkty 2, 3 i 6, I-94 punkty 2 i 3 oraz zamiana `OccurrenceStatusUi` na enum domenowy z I-94 punktu 6. Nie proponuj ich ponownie bez nowego powodu.
- Uzasadnienie: I-93 przebudowuje dopuszczanie edycji, które działa i nie ma znanego wyścigu; przebudowa niesie ryzyko nowego wyścigu bez korzyści dla użytkownika. Opisana w I-93 różnica między lambdą `hasDraft` a kolektorem w `SemesterViewModel` nie jest błędem, bo `releaseIfNoDraft()` sprawdza lambdę z `courseFormOpen`. Wspólny kalendarz z najniższym identyfikatorem ma trzy kopie na trzech różnych typach. Zysk wydajności z I-92 punktów 2, 3 i 6 jest niezauważalny przy wielkości planu. I-94 punkty 2 i 3 zmieniają wiele plików bez skutku dla użytkownika. `OccurrenceStatusUi` ma własne nazwy, etykiety i ikony.

## 2026-10-10: Wykonanie poprawek z audytu (I-84 do I-90)

- Wykonanie (agent na zlecenie użytkownika, polecenie „wykonaj wszystkie poprawki z audytu”): ViewModele ekranów są pobierane w celach nawigacji, a w `MainActivity` zostały cztery ViewModele powłoki; `SemesterViewModel` żyje w podgrafie semestru i zbiera `observeSemesterConfiguration`. Dopuszczanie edycji wobec synchronizacji trzyma ViewModel przez `PlanEditSession` zamiast kompozycyjnego `TrackPlanEditing`; wpisany znak trafia do stanu od razu, a odświeżenie przed edycją zachowuje wpisany tekst (regresja znaleziona przy odbiorze: pierwszy znak trafiał na koniec tekstu). Górny pasek deklaruje cel nawigacji (`TopBarState`). Widget i synchronizacja obserwują jeden strumień `PlanChanges`, a własny zapis pobranego planu rozpoznaje skrót planu. Kontrakt kopii zapasowej używa rekordów zamiast encji Room, a sprawdzenie i zastąpienie planu to jedna transakcja `replaceIfCurrent` w `data`. Identyfikatory w domenie i stanie interfejsu są `Long`. Nowe pakiety `settings` i `text`; `ActivePlanSource` w `data`.
- Decyzje agenta przy planowaniu, zatwierdzone przez użytkownika: komunikaty dat w kreatorze ujednolicone z ekranem semestru („Podaj poprawną datę.”, „Koniec nie może być wcześniejszy od początku.”; zgoda 2026-10-11); semestr zastępczy po usunięciu, imporcie i synchronizacji to semestr obejmujący dziś, a bez takiego najpóźniej zaczynający się; B6 zrobione tylko dla kart (zgoda na te dwie decyzje 2026-10-10) (kropka koloru i znaczniki kalendarza czytają motyw w funkcji `@Composable`).
- Decyzja użytkownika z 2026-10-10: widget zachowuje wszystkie rozmiary z `FEATURES.md`. Odrzucone: zmniejszenie liczby rozmiarów (druga część G1 z audytu), bo użytkownik woli więcej możliwości dopasowania widgetu niż niewielki zysk wydajności.

## 2026-10-10: Decyzje po audycie jakości kodu (I-84 do I-90)

- Fakty: Audyt z 2026-10-09 (plik `docs/audit_09102026.md`, usunięty 2026-10-11, jest w historii repozytorium) wskazał reguły planu liczone poza `ScheduleResolver`, wszystkie ViewModele w zakresie `MainActivity`, encje Room w kontrakcie kopii zapasowej, nadmiarowe uruchomienia synchronizacji, martwy kod i kilka odstępstw od zapisanych zasad.
- Decyzje użytkownika:
  - Reguły planu przechodzą do `ScheduleResolver` przed I-81. `ResolvedSchedule` zwraca odwołane terminy, status terminu i stan tygodnia, a szczegóły terminu, „Plan”, „Dzisiaj” i widget biorą je z wyniku resolvera (I-85).
  - Próg okienek trafia do `PlanDisplaySettings`, a liczbę okienek zwraca `ActivePlan`, aby widget i powiadomienia mogły je kiedyś pokazać bez osobnego strumienia ustawień. Granice „minimalna przerwa do 20 minut” i „próg okienka od 20 minut” są w jednym obiekcie domenowym (I-85).
  - Zakres ViewModeli: `AppViewModel`, `SettingsViewModel`, `UpdateViewModel` i `SyncViewModel` zostają w `MainActivity`, bo obsługują powłokę aplikacji. `TodayViewModel`, `ScheduleViewModel`, `OccurrenceViewModel`, `ClassEditViewModel`, `SetupViewModel` i `StudyProgramsViewModel` są pobierane w celu nawigacji przez `koinViewModel()`. `SemesterViewModel` żyje w zakresie podgrafu semestru, bo ekran semestru i jego podekrany dzielą szkic (I-86).
  - Kontrakt kopii zapasowej i synchronizacji używa zwykłego modelu zamiast encji Room, a sprawdzenie i zastąpienie planu przy synchronizacji są jedną transakcją w `data` (I-87, przed I-81).
  - Wyzwalacze synchronizacji są węższe: próba „po otwarciu aplikacji” startuje z `MainActivity`, a nie przy każdym starcie procesu; po zamknięciu formularza tylko wtedy, gdy poprzednia próba czekała na formularz. Własny zapis pobranego planu rozpoznaje skrót planu zamiast okna 2 sekund (I-88).
  - Poprawki z audytu (I-84 do I-90) są wykonywane na gałęzi I-79 (`task/I-79-hide-study-programs`), a nie na osobnych gałęziach od `main`, bo zmieniają te same pliki co I-79.
  - Pozostałe propozycje audytu są zaakceptowane i rozpisane w I-84, I-88, I-89 i I-90. Zmniejszenie liczby rozmiarów widgetu (G1) wymaga osobnego wariantu, bo progi opisuje `FEATURES.md`.

## 2026-10-09: Wykonanie I-79 (ukrywanie kierunków)

- Decyzja użytkownika: gdy na telefonie są ukryte wszystkie kierunki aktywnego semestru, widget pokazuje datę i tekst „Wszystkie kierunki są ukryte na tym telefonie.”, tak jak „Dzisiaj”. Odrzucone: widget jak w dniu bez zajęć, bo sugerowałby wolny dzień.
- Wykonanie (agent na zlecenie użytkownika): filtr ukrytych kierunków usuwa tylko ich zajęcia, a przypisania zostawia, aby przy wszystkich ukrytych „Dzisiaj” dalej pokazywało tydzień semestru, jak na makiecie D7. Opcje pola „Kierunek” i legenda kalendarza w „Planie” pomijają ukryte kierunki przez `visibleAssignments`.
- Decyzja użytkownika po przeglądzie kodu I-79: przefiltrowany plan ma osobny typ `VisiblePlanData`, który tworzy tylko `visibleTo`; `ActivePlanProvider.schedule` i wariant `resolve` dla wielu dni przyjmują ten typ, więc „Plan” i planer powiadomień filtrują raz, a siatka kalendarza nie dostanie ukrytych zajęć przez pomyłkę. Odrzucone: filtrowanie już w `ActivePlanSource`, bo szczegóły terminu i formularz potrzebują pełnych danych. Zapominanie ukrycia kierunków, których już nie ma, robi jeden obserwator listy kierunków (`retainExistingHiddenPrograms` w `MakApplication`) zamiast `StudyProgramsViewModel` i bramki synchronizacji; czyszczenie po pierwszym pobraniu i imporcie zostaje jawne. Przeniesienie `SettingsPreferences` poza pakiet `ui` trafiło do pomysłów w `QUEUE.md`.
- Naprawa przy odbiorze I-79 (agent na zlecenie użytkownika): widget nie odświeżał się po zmianie danych albo ustawień w ciągu około 45 sekund od poprzedniego odświeżenia, bo aktualizacja działającej sesji Glance tylko przerysowuje treść, a dane były wczytywane raz przed `provideContent`. Widget obserwuje teraz dane w sesji przez `WidgetPlanLoader.states()`.

Limit: 20 wpisów datowanych. Przy dodaniu kolejnego przenieś najstarszy do `log_archive/<rok>.md` w tym samym commicie. Zachowaj treść i kolejność archiwizowanych wpisów.
