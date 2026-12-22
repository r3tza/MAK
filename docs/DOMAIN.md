# Reguły planu i model domenowy

Ten dokument zawiera zaakceptowane reguły semestrów, kierunków, wystąpień i kolizji. Granice warstw i repozytoriów są w `ARCHITECTURE.md`.

## Semestr i tygodnie A/B

Ustawienia semestru są potrzebne od pierwszej wersji, ponieważ określają automatyczny rytm tygodni A/B.

Użytkownik może mieć wiele semestrów. Semestr grupuje kierunki i plan na dany okres, ale globalny kierunek może występować w wielu semestrach. Użytkownik wybiera aktywny semestr w ustawieniach; ekrany, widget i powiadomienia korzystają wyłącznie z jego planu.

`Semester` przechowuje identyfikator, nazwę, np. „Semestr zimowy 2026/27”, oraz stan aktywności. Daty i rytm A/B należą do `AcademicCalendar`.

`AcademicCalendar` przechowuje datę rozpoczęcia, datę zakończenia, oznaczenie pierwszego tygodnia oraz korekty. `SemesterProgram` łączy semestr z globalnym kierunkiem i wskazuje kalendarz. Kilka kierunków może używać tego samego kalendarza; kierunek z innej uczelni może mieć osobny.

Kalkulator tygodnia powinien:

1. sprawdzić, czy data mieści się w zakresie kalendarza kierunku;
2. znaleźć poniedziałek tygodnia zawierającego datę rozpoczęcia kalendarza;
3. obliczyć liczbę pełnych tygodni od tego poniedziałku i naprzemiennie przypisywać A/B;
4. zastosować ostatnią korektę „Od tego tygodnia” obowiązującą dla wskazanego tygodnia, licząc naprzemienność od jej daty;
5. jeśli istnieje korekta „Tylko ten tydzień”, zastosować ją zamiast wyniku z poprzedniego kroku.

Każda korekta dotyczy jednego `AcademicCalendar` i wskazuje poniedziałek tygodnia, oznaczenie A/B oraz zakres. Zmiana pojedyncza nie wpływa na kolejny tydzień. Zmiana przyszła zaczyna nową sekwencję; następna zmiana przyszła może ją ponownie przestawić. Dla jednego tygodnia i zakresu obowiązuje najwyżej jedna korekta. Kierunki wskazujące ten sam kalendarz zawsze współdzielą daty, rytm A/B i korekty jako jeden zestaw.

Przykład: pierwszy tydzień semestru to A, więc następny to B. Jeśli trzeci tydzień zostanie jednorazowo oznaczony B, czwarty nadal będzie B według automatycznej sekwencji. Jeśli trzeci tydzień zostanie oznaczony B „Od tego tygodnia”, czwarty będzie A.

Poza zakresem semestru aplikacja powinna jasno pokazać, że nie ma aktywnego semestru. Nie należy opierać działania wyłącznie na numerze tygodnia ISO, ponieważ uczelniana numeracja może zaczynać się w innym miejscu.

Ustawienia semestrów umożliwiają dodanie, edycję, wybór i usunięcie semestru. Aktywny semestr zmienia tylko jawny wybór w ustawieniach albo kreator; otwarcie konfiguracji semestru go nie zmienia. Usunięcie wymaga potwierdzenia, usuwa plan, powiązania i nieużywane kalendarze, ale zachowuje globalne kierunki. Po usunięciu aktywnego semestru, po imporcie pliku bez aktywnego semestru i przy pierwszej synchronizacji aplikacja wybiera semestr zastępczy jedną regułą: ten, którego kalendarz obejmuje dzisiejszą datę, a bez takiego ten, który zaczyna się najpóźniej (decyzja z 2026-10-10, I-89). Jeśli nie ma żadnego, pokazuje stan pusty z przyciskiem „Skonfiguruj plan” i nie otwiera kreatora automatycznie. Semestr utworzony w kreatorze staje się aktywny tylko wtedy, gdy dzisiejsza data mieści się w zakresie jego kalendarza albo gdy nie ma żadnego aktywnego semestru. W pozostałych przypadkach zostaje zapisany jako nieaktywny, a dotychczasowy aktywny semestr się nie zmienia.

## Dni wolne

Decyzja użytkownika z 2026-10-09 (I-81, I-82). Dzień wolny to zakres dat (od i do, włącznie; jeden dzień to zakres jednodniowy) z opcjonalną nazwą, np. „Przerwa świąteczna”, należący do jednego `AcademicCalendar`. Jeden zapis w formularzu może utworzyć ten sam zakres w kilku kalendarzach.

W dniu wolnym kalendarza zajęcia cykliczne kierunków używających tego kalendarza nie odbywają się. Nie są usuwane ani zapisywane jako odwołania, tylko pomijane przez `ScheduleResolver`, więc po usunięciu dnia wolnego wracają razem z notatkami. Terminy jednorazowe i terminy przeniesione na dzień wolny pozostają, bo tak użytkownik zapisuje odrabianie zajęć. Termin przeniesiony z dnia wolnego na inny dzień także pozostaje; pomijany jest tylko termin, który bez przeniesienia odbyłby się w dniu wolnym, również ze zmienioną godziną, salą albo prowadzącym, a odwołanie takiego terminu nie trafia do listy odwołanych (decyzja użytkownika z 2026-10-11). Pominięte zajęcia nie tworzą kolizji, okienek ani powiadomień.

Widok pokazuje dzień jako wolny, gdy dzień wolny mają wszystkie kalendarze, których dotyczy widok: wszystkie kalendarze semestru obejmujące tę datę albo kalendarz kierunku wybranego w filtrze „Planu”.

Dni wolne nie zmieniają rytmu A/B. Gdy uczelnia po przerwie zaczyna inną literą, służy do tego korekta „Od tego tygodnia”; w kroku I-82 formularz dni wolnych może ją utworzyć sam dla każdego zakresu, także jednego dnia (decyzja użytkownika z 2026-10-12; wcześniej wymagany był pełny tydzień od poniedziałku do piątku): korekta „Od tego tygodnia” zaczyna się w pierwszy poniedziałek po ostatnim dniu zakresu, w każdym wybranym kalendarzu, który obejmuje ten poniedziałek (decyzja użytkownika z 2026-10-11).

Dni wolne są częścią planu: trafiają do eksportu JSON i synchronizacji.

## Kierunki

Model `StudyProgram`:

- `id`;
- `name`;
- `color`.

Aplikacja nie jest ograniczona do dwóch kierunków. Kierunek istnieje niezależnie od semestru i może być użyty ponownie. `SemesterProgram` łączy go z semestrem oraz kalendarzem. Kolor kierunku jest widoczny na liście zajęć, w filtrach i w widgetach.

Kierunek może być wyłączony na telefonie (I-79). Plan widoczny dla użytkownika, kolizje, okienka, widget i powiadomienia pomijają zajęcia wyłączonych kierunków. Dane wyłączonego kierunku pozostają bez zmian i wracają po jego włączeniu. Wyłączenie nie jest częścią planu, więc nie zmienia eksportu ani synchronizacji.

## Prowadzący

Prowadzący jest opcjonalnym polem tekstowym zajęć. Aplikacja nie utrzymuje osobnej kartoteki, identyfikatorów, adresów e-mail ani tytułów prowadzących.

## Model danych zajęć

Model aplikacyjny `ClassItem` oraz odpowiadający mu `ClassEntity` powinien zawierać:

- `id`;
- `semesterProgramId`;
- `name`;
- `type`;
- `teacherName` - opcjonalne;
- `dayOfWeek`;
- `startTime`;
- `endTime`;
- `room` - opcjonalne;
- `building` - opcjonalne;
- `group` - opcjonalne;
- `recurrence`;
- `date` - używane dla zajęć jednorazowych;
- `classNote` - opcjonalna notatka wspólna dla wszystkich wystąpień;
- `startsOn` i `endsBefore` - opcjonalne daty początku włącznie i końca wyłącznie. Działają wewnątrz kalendarza kierunku, z jego rytmem A/B.

`recurrence` przyjmuje wartości:

```text
EVERY_WEEK
A_WEEK
B_WEEK
ONCE
```

W kodzie warto używać nazwy `ClassItem` zamiast samego `Class`, ponieważ `Class` koliduje znaczeniowo z podstawowym typem Kotlin/Java i utrudnia czytanie kodu.

Model korekty tygodnia `WeekOverride` zawiera `id`, `academicCalendarId`, `weekStartDate` (poniedziałek), `weekType` (`A` lub `B`) oraz `scope` (`ONE_WEEK` albo `FROM_WEEK`). Korekty są przechowywane osobno od zajęć i obejmowane eksportem.

Model notatki do konkretnego wystąpienia `OccurrenceNote` zawiera:

- `id`;
- `classId`;
- `occurrenceDate` - data oryginalna terminu, czyli data wynikająca z planu cyklicznego, a dla zajęć jednorazowych ich data;
- `body`.

Notatka należy do terminu, nie do dnia w kalendarzu. Przeniesienie, zmiana, odwołanie i przywrócenie terminu nie zmieniają notatki: po przeniesieniu jest widoczna przy terminie w nowej dacie, po odwołaniu pozostaje zapisana i wraca po przywróceniu. W bazie obowiązuje najwyżej jedna notatka do danego wystąpienia zajęć. Notatka do zajęć jest przechowywana przy `ClassEntity`, a `OccurrenceNote` pozostaje osobną tabelą, aby zmiana jednej daty nie modyfikowała pozostałych wystąpień.

## Przedmiot

Przedmiot to wszystkie zajęcia o tej samej nazwie w tym samym kierunku semestru. Porównanie nazw pomija wielkość liter oraz spacje na początku i końcu. Należą do niego wszystkie typy zajęć, części serii podzielonej „Od wybranej daty” i terminy jednorazowe. Terminy przedmiotu wyznacza `ScheduleResolver`, razem z odwołanymi i z terminami przeniesionymi poza kalendarz kierunku (I-120). Przedmiot nie jest osobnym rekordem w bazie.

## Zmiany pojedynczych wystąpień

Stały wpis tygodniowy nie wystarcza do obsługi odwołanych i przeniesionych zajęć. Model `OccurrenceChange` opisuje zmianę jednego terminu zajęć cyklicznych:

- `id`;
- `classId`;
- `originalDate` - data wystąpienia wynikająca z planu cyklicznego;
- `kind`: `CANCELLED` albo `MODIFIED`;
- `targetDate` - używane przy przeniesieniu na inną datę;
- opcjonalnie nowa godzina rozpoczęcia i zakończenia, sala, budynek, prowadzący oraz notatka.

Z ekranu szczegółów konkretnego terminu użytkownik może wybrać:

- „Odwołaj ten termin”;
- „Zmień tylko ten termin”;
- „Przenieś ten termin”;
- „Przywróć termin”, jeśli wcześniej zapisano zmianę.

Zajęcia mają najwyżej jedną zmianę danego terminu, więc odwołanie terminu zmienionego albo przeniesionego zastępuje jego zmianę odwołaniem. Odwołany termin stoi wtedy w dacie z planu, „Przywróć termin” przywraca termin z planu, a notatka do terminu zostaje (decyzja użytkownika z 2026-10-14, I-101).

Odrabianie albo inne dodatkowe spotkanie jest zapisywane jako `ClassEntity` z `recurrence = ONCE` i konkretną datą. Formularz może skopiować nazwę, kierunek, prowadzącego i typ z istniejących zajęć, ale zapis pozostaje niezależny od cyklu.

Zmiany wystąpień są stosowane po rozwinięciu planu cyklicznego i przed wykrywaniem kolizji. Usunięcie albo edycja zmiany nie modyfikuje bazowego wpisu zajęć.

Edycja bazowego wpisu zajęć nie usuwa ani nie przenosi jego zmian wystąpień i notatek do wystąpień. Jeśli nowy dzień tygodnia, cykl, data zajęć jednorazowych albo kalendarz kierunku sprawia, że część tych danych dotyczy dat, w których zajęcia już się nie odbywają, formularz przed zapisem informuje, ile zmian i notatek przestanie być widocznych. Dane zostają zachowane, są obejmowane eksportem i wracają, gdy poprzedni termin zostanie przywrócony.

Wystąpienie identyfikują zajęcia i data oryginalna terminu, a nie data, w której termin faktycznie się odbywa. Para jest unikalna, bo zajęcia mają najwyżej jeden termin z danej daty planu. Dzięki temu termin przeniesiony na dzień, w którym te same zajęcia mają zwykły termin, pozostaje osobnym wystąpieniem z własną kolizją, zmianą i notatką.

### Edycja serii od daty

Gdy użytkownik wybiera „Od wybranej daty”, dotychczasowa seria kończy się przed oryginalną datą terminu. Zmieniona część zaczyna się w tej dacie i dziedziczy dotychczasową datę końca, jeśli istnieje. Przy edycji od początku wydzielonej części wystarczy zaktualizować jej wpis. „Cała seria” edytuje wybrany wpis i zachowuje jego daty graniczne (I-114).

Zmianę wpisów i przypisań zapisujemy atomowo. Notatki do wystąpień oraz zmiany odwołania, godzin, sali i przeniesienia od granicy przechodzą z dotychczasowego wpisu na nowy według oryginalnej daty terminu. Dotyczy to także terminu przeniesionego na dzień po drugiej stronie granicy. Jeżeli nowy dzień lub cykl ukryje którąś z tych informacji, zapis zachowuje ją i ostrzega przed zastosowaniem zmiany. Wcześniejsze pola zajęć, notatki i wyjątki pozostają przy dotychczasowym wpisie.

## Okienka

Okienko jest przerwą dłuższą niż ustawiony próg między końcem jednego bloku zajęć a początkiem następnego. Liczyć je ze wspólnego planu wszystkich kierunków aktywnego semestru, także gdy kierunki używają różnych kalendarzy akademickich. Domyślny próg wynosi 30 minut, więc przerwa trwająca dokładnie 30 minut nie jest okienkiem. Próg wynosi co najmniej 20 minut, a minimalna przerwa (sekcja „Kolizje”) najwyżej 20 minut, więc przerwa nigdy nie jest jednocześnie okienkiem i kolizją. Nie liczyć czasu przed pierwszymi ani po ostatnich zajęciach dnia. Odwołane zajęcia pominąć, a zmiany i przeniesienia uwzględnić. Nakładające się zajęcia najpierw połączyć w blok czasu, aby kolizja nie tworzyła fałszywego okienka.

Obliczanie liczby okienek należy do domeny i korzysta z tego samego aktywnego planu co wykrywanie kolizji.

Powiadomienia o okienkach (decyzja użytkownika z 2026-10-11, I-98) korzystają z tych samych okienek co licznik: zajęcia widocznego planu dnia (bez kierunków ukrytych na telefonie i bez odwołanych zajęć, ze zmianami i przeniesieniami), połączone w bloki, i próg okienka z ustawień planu. Każde okienko wyznaczają zajęcia bloku, który kończy się na jego początku. Powiadomienie „dzień wcześniej” wymienia wszystkie okienka dnia. Powiadomienie „przed zajęciami” przychodzi z wybranym wyprzedzeniem przed początkiem najwcześniejszych zajęć tego bloku, osobno dla każdego okienka. Przed pokazaniem aplikacja sprawdza bieżący plan: powiadomienie wieczorne pokazuje się tylko dzień przed datą okienek, gdy nadal istnieją okienka po tych samych zajęciach, a powiadomienie przed zajęciami tylko wtedy, gdy okienko po tych zajęciach nadal istnieje i zajęcia się nie skończyły.

## Kolizje

Kolizja występuje, gdy dwa aktywne zajęcia tego samego dnia mają przedziały czasu, które się nakładają, albo gdy przerwa między końcem jednych a początkiem drugich nie jest dłuższa niż minimalna przerwa. Dotyczy to także zajęć z dwóch różnych kierunków. Minimalną przerwę użytkownik ustawia globalnie w minutach, tak jak próg okienka; domyślnie wynosi 0, więc przedziały stykające się końcem i początkiem, np. 10:00–11:00 oraz 11:00–12:00, są kolizją, a przerwa 1 minuty już nie. Przy minimalnej przerwie 10 minut kolizją są też zajęcia kończące się o 9:45 i zaczynające o 9:55, ale nie te zaczynające o 9:56. Kolizja bez nakładania jest liczona, oznaczana i zgłaszana dokładnie tak samo jak kolizja z nakładaniem: przy obu zajęciach, w liczbie kolizji, na widgecie i w powiadomieniach (decyzja użytkownika z 2026-10-09, I-80; wcześniej stykające się przedziały nie były kolizją). Uzasadnienie: zajęcia w innych budynkach bez przerwy są takim samym problemem jak nakładające się.

Przykład:

```text
Programowanie  10:00–11:30
Matematyka     11:00–12:30
```

Wynik: kolizja trwająca 30 minut.

Kolizję należy oznaczyć przy obu zajęciach i pokazać jej czas trwania po wejściu w szczegóły; przy kolizji bez nakładania zamiast zakresu pokazać przerwę i godzinę końca wcześniejszych zajęć: „Bez przerwy o 09:45” albo „Przerwa 5 min o 09:45” (I-80, decyzja użytkownika z 2026-10-09). Jest to ostrzeżenie i informacja o ograniczeniu planu, a nie komunikat o winie użytkownika. Aplikacja nie proponuje zmiany terminu, nie wybiera rozwiązania za użytkownika i nie modyfikuje planu automatycznie. Użytkownik sam decyduje, czy skontaktować się z uczelnią, opuścić jedno z zajęć albo ręcznie zapisać zmianę wystąpienia.
