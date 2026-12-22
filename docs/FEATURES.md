# Funkcje i zachowanie interfejsu

Ten dokument opisuje docelowe zachowanie ekranów i widgetu. Bieżące braki są w `KNOWN_ISSUES.md`, status zadań w `QUEUE.md`, a najbliższe kroki w `PLAN.md`.

## Nawigacja

Telefon działa w orientacji pionowej, a urządzenie o najkrótszym boku od 600 dp w obu orientacjach (`ARCHITECTURE.md`, „Praktyczne mobile-first”).

### Start aplikacji

Przy uruchomieniu Android 12+ pokazuje systemowy ekran startowy z ikoną aplikacji. Aplikacja przytrzymuje go, dopóki nie odczyta zapisanego motywu, najwyżej 1 s. Potem, do czasu wczytania aktywnego planu, widać ekran ładowania z pełną nazwą „Mój Akademicki Kalendarz” na tle motywu; znika on najpóźniej po 2 s i nie wraca po obrocie ekranu. Ekran „Dzisiaj” nie pokazuje stanu „Brak aktywnego semestru”, zanim baza odpowie. Wybrany w aplikacji motyw jest przekazywany systemowi (`UiModeManager.setApplicationNightMode`), więc ekran startowy i tło okna mają ten sam motyw co aplikacja. Ekran startowy pokazuje tylko tło motywu, bez ikony. Po jego zniknięciu ekran ładowania gra animację „Rozkwit” (1,6 s): najpierw pojawia się makówka na białym kole, potem pięć płatków kolejno wyrasta wokół niej z lekkim obrotem, a pod kwiatem od początku animacji rozwija się od środka pełna nazwa. Animacja gra przy zimnym starcie i zawsze do końca; plan wczytuje się w tym czasie w tle (decyzja z 2026-09-27). Jeśli dane nie są jeszcze gotowe, jaśniejsza fala obiega płatki co 1,5 s; ekran ładowania znika przez przenikanie (250 ms). Start w działającym procesie pokazuje od razu gotowy kwiat i nazwę tylko na czas wczytywania. Przy wyłączonych animacjach systemu (skala animacji 0) kwiat i nazwa są statyczne.

### Dolny pasek

Dolny pasek zawiera trzy pozycje:

- **Dzisiaj** - zajęcia z bieżącego dnia;
- **Plan** - tygodniowy plan zajęć;
- **Dodaj** - formularz nowych zajęć.

Od 600 dp szerokości okna te same pozycje są w bocznym pasku po lewej stronie, a dolnego paska nie ma.

Ustawienia są dostępne z menu w prawym górnym rogu. Kliknięcie zajęć na ekranie „Dzisiaj” lub „Plan” otwiera ekran szczegółów i edycji.

Jeśli aplikacja nie ma jeszcze semestru, ekran „Dzisiaj” pokazuje stan pusty z przyciskiem „Skonfiguruj plan” i akcją „Pobierz plan z konta Google”, która otwiera ekran synchronizacji. Gdy połączona synchronizacja wymaga działania (wybór wersji, ponowna zgoda Google albo trwały błąd), „Dzisiaj” pokazuje pod nagłówkiem ostrzeżenie prowadzące do ekranu synchronizacji: przy konflikcie wersji „Plan różni się na telefonie i na Dysku” z akcją „Wybierz wersję”, przy innym problemie jego opis z akcją „Otwórz”. Kreator otwiera się po tej akcji i tworzy pierwszy semestr, kierunek, kalendarz oraz przypisanie. Ustawienia pozwalają później dodawać, wybierać, konfigurować i usuwać semestry.

Gdy istnieją już globalne kierunki, krok „Dodaj kierunek” w kreatorze pozwala wybrać „Nowy kierunek” albo „Wybierz istniejący”. Wybrany istniejący kierunek zachowuje nazwę i kolor, a kreator nie tworzy jego kopii. Po zapisie kroku wybór kierunku jest zablokowany do końca kreatora, bo zmiana zmieniłaby nazwę współdzielonego kierunku albo zostawiła w semestrze drugie przypisanie; nazwę i kolor kierunku utworzonego w kreatorze nadal można poprawić.

Gdy wcześniejszy semestr ma kierunki, krok „Dodaj kierunek” ma na górze akcję „Użyj kierunków z poprzedniego semestru” (decyzja użytkownika z 2026-12-22, I-115). Poprzedni semestr to ten z kierunkami, który zaczyna się najpóźniej przed datą początku wpisaną w kroku „Utwórz semestr”. Akcja otwiera dialog „Kierunki z semestru „{nazwa}”” z listą kierunków. Wszystkie są zaznaczone, a kierunek z własnym kalendarzem ma pod nazwą „Osobne tygodnie A/B”. „Dodaj {N}” zapisuje semestr razem z zaznaczonymi kierunkami w jednej transakcji i przechodzi do kroku „Dodaj zajęcia”. Kierunki, które miały wspólny kalendarz, mają go też w nowym semestrze. Kierunek z osobnym kalendarzem dostaje osobny, z datami i pierwszym tygodniem nowego semestru. Zajęcia, korekty tygodni, dni wolne i notatki nie są kopiowane. Błąd zapisu zostawia dialog z tym samym wyborem i pokazuje „Nie udało się dodać kierunków.”. Akcji nie ma po zapisaniu kierunku w kreatorze ani w formularzu „Dodaj kolejny kierunek”.

Krok „Dodaj zajęcia” pokazuje kierunki zapisane w semestrze („Kierunek w semestrze” albo „Kierunki w semestrze” z listą nazw), akcję „Dodaj kilka zajęć” (tylko w aktywnym semestrze, I-121) i akcję „Dodaj kolejny kierunek” między dodaniem zajęć a zakończeniem kreatora, także dla semestru nieaktywnego. Akcja otwiera formularz „Dodaj kolejny kierunek” dla tego samego semestru: pusta nazwa, kolor o odcieniu odległym od kierunków już dodanych w kreatorze, wybór „Nowy kierunek” albo „Wybierz istniejący” bez kierunków już przypisanych do semestru oraz sekcja „Tygodnie A/B” z opcjami „Wspólne z pierwszym kierunkiem” (domyślnie, ten sam kalendarz i te same korekty) i „Osobne dla tego kierunku” (własny kalendarz z tymi samymi datami). Zapis używa tych samych operacji co dodanie kierunku w ustawieniach semestru, wraca do kroku „Dodaj zajęcia” i pokazuje „Dodano kierunek”; błąd zostawia formularz z wpisanymi danymi i pokazuje „Nie udało się dodać kierunku.”. „Wstecz” w tym formularzu wraca do kroku „Dodaj zajęcia” bez zapisu. Jeśli Android zakończy proces aplikacji po zapisie semestru, kreator wraca do kroku „Dodaj zajęcia” tego semestru. Później kierunki dodaje się na ekranie „Kierunki” w ustawieniach albo w ustawieniach semestru.

Semestr utworzony w kreatorze staje się aktywny tylko wtedy, gdy dzisiejsza data mieści się w jego kalendarzu albo gdy nie ma aktywnego semestru (`DOMAIN.md`). W przeciwnym razie komunikat po zapisie brzmi „Utworzono semestr i kierunek. Aktywny semestr się nie zmienił.”, a krok „Dodaj zajęcia” pokazuje informację „Semestr zapisany” oraz akcje „Ustaw jako aktywny i dodaj zajęcia”, „Zakończ” (powrót do ustawień) i „Wstecz”. Formularz zajęć zapisuje do aktywnego semestru, więc kreator nie otwiera go dla semestru nieaktywnego.

„Wstecz” w krokach kreatora i „Wróć do ustawień” w kroku „Utwórz semestr” są przyciskami tekstowymi po lewej stronie, pod pozostałymi akcjami. Systemowy gest wstecz robi to samo co ta akcja; w kroku „Utwórz semestr” bez akcji „Wróć do ustawień” zamyka kreator (`ARCHITECTURE.md`, sekcja 4). Kreator otwarty z ustawień („Ustawienia” albo „Semestry”) stoi w historii nawigacji nad tym ekranem, więc „Wróć do ustawień”, „Zakończ” przy semestrze nieaktywnym i gest wstecz w pierwszym kroku zamykają kreator i wracają do niego; kolejny gest wstecz nie otwiera kreatora ponownie (I-99).

## Ekran „Dzisiaj”

To domyślny ekran otwierany po uruchomieniu aplikacji. Od 840 dp szerokości okna karta podsumowania stoi po lewej, a lista zajęć po prawej, łącznie najwyżej 1040 dp; bez aktywnego semestru ekran zostaje w jednej kolumnie.

Powinien pokazywać:

- dzień tygodnia i pełną datę;
- gradientową kartę podsumowania z nagłówkiem „Twój plan na dziś”, a w dniu bez zajęć „Dziś bez zajęć”, oraz trzema równymi kolumnami „Zajęcia”, „Kolizje” i „Okienka”; każda kolumna ma etykietę u góry i liczbę poniżej;
- czerwony kolor liczby kolizji, gdy jest większa od zera, oraz zielony, gdy wynosi zero; pozostałe liczby zachowują neutralny kolor;
- wszystkie aktywne zajęcia w kolejności od najwcześniejszego;
- kolor kierunku;
- oznaczenie wykrytych kolizji;
- stan pusty, gdy danego dnia nie ma zajęć.

Definicja okienka i reguła jego liczenia są w `DOMAIN.md`, sekcja „Okienka”. Użytkownik może zmienić próg globalnie w ustawieniach.

`TodayViewModel` umieszcza liczbę zajęć, unikalnych kolizji i okienek w stanie widoku. Karta zachowuje obecny gradient w motywie jasnym i nie pokazuje ozdobnej ikony. W motywie ciemnym używa ciemniejszego gradientu `#2C3F94` do `#1C2A6A` z krawędzią 1 dp w bieli o kryciu 8% zamiast cienia, aby nie była najjaśniejszym elementem ekranu (decyzja z 2026-09-29, I-63). Nagłówek karty jest pogrubiony, większy od etykiet kolumn (17 sp), w pełni biały i oznaczony semantycznie jako nagłówek. Przy braku zajęć nagłówek brzmi „Dziś bez zajęć” zamiast „Twój plan na dziś”, a karta pokazuje trzy wartości równe zero, bez dodatkowego tekstu pod liczbami. Pionowe separatory między kolumnami są wyraźnie widoczne na gradiencie (biel 50% krycia, 40 dp wysokości). Układ musi zachować czytelność i semantykę przy szerokości 320 dp oraz w motywie jasnym i ciemnym. Etykiety kolumn są w pełni białe, mieszczą się w jednej linii i przy dużej czcionce zmniejszają się do 12 sp; przy skali 2,0 dopuszczalny jest wielokropek, a pełną etykietę czyta czytnik ekranu. Nad kartą są tylko data oraz wiersz z tygodniem A/B i semestrem, bez nadtytułu „Dzisiaj”, a tytuł listy „Zajęcia” nie ma podpisu o kolejności (decyzja z 2026-09-28: te elementy powtarzały zaznaczoną pozycję paska i stały porządek; nagłówek karty podsumowania zostaje).

### Plan na jutro

Decyzje użytkownika z 2026-10-21 (I-111):

- 2 godziny po końcu ostatnich zajęć dnia „Dzisiaj” i widget pokazują plan następnego dnia kalendarzowego; w dniu bez zajęć przełączenie następuje o 18:00;
- gdy jutro nie ma zajęć, ekran i widget pokazują „Jutro bez zajęć”, a nie najbliższy dzień z zajęciami;
- karta podsumowania liczy zajęcia, kolizje i okienka pokazanego dnia;
- funkcję wyłącza przełącznik „Pokazuj jutrzejszy plan wieczorem” w sekcji „Wygląd” ustawień, domyślnie włączony;
- dzisiejsze zajęcia pozostają dostępne w „Planie”;
- po przełączeniu tytuł ekranu brzmi „Jutro, {dzień tygodnia}, {data}” (na przykład „Jutro, środa, 22 października”), nagłówek karty „Twój plan na jutro”, a bez zajęć „Jutro bez zajęć”; jutro wolne wygląda jak dzień wolny dzisiaj (baner, nagłówek „Dzień wolny”); widget ma w nagłówku ten sam tytuł i żadne jutrzejsze zajęcia nie są oznaczone jako „Teraz”;
- gdy ostatnie zajęcia kończą się o 22:00 lub później, przełączenia nie ma; dzień wolny bez zajęć liczy się jak dzień bez zajęć (18:00); odwołane zajęcia nie wyznaczają końca ostatnich zajęć, a dzień ze wszystkimi zajęciami odwołanymi przełącza się o 18:00;
- widget ma jeden przybliżony alarm (`AlarmManager.set`, bez wybudzania): odświeża go na początku i końcu dzisiejszych zajęć, przełącza na plan na jutro albo odświeża o północy, zależnie od tego, co nastąpi najpierw, więc system może opóźnić aktualizację; po restarcie telefonu, zmianie czasu i aktualizacji aplikacji alarm jest ustawiany od nowa; ekran „Dzisiaj” przelicza moment przełączenia przy każdym powrocie na ekran.

### Struktura karty zajęć

Kartę zajęć zbudować jako czytelną siatkę z dwiema głównymi kolumnami. Lewa kolumna ma stałą szerokość i pokazuje godzinę rozpoczęcia oraz zakończenia, a pod nimi ikonę stanu terminu, jeśli termin jest odwołany, zmieniony (także przeniesiony) albo jednorazowy (wariant bez pilli z 2026-09-28). Prawa zawiera dane zajęć. Kolumny rozdziela subtelny pionowy separator. W prawej części użyć cienkich poziomych separatorów między informacjami podstawowymi, statusem kolizji i notatkami. Nie obramowywać każdej komórki osobno.

Kolejność sekcji w prawej kolumnie:

1. Nazwa zajęć.
2. Nazwa kierunku w kolorze kierunku oraz neutralny tekst typu zajęć.
3. Sala, budynek i prowadzący.
4. Status kolizji, jeśli występuje.
5. Notatki, jeśli występują.

Pionowy pasek przy krawędzi karty używa koloru kierunku dopasowanego do kontrastu co najmniej 3:1 z tłem karty. Nazwa kierunku jest pogrubionym tekstem w tym samym odcieniu, przyciemnionym w motywie jasnym i rozjaśnionym w ciemnym tak, aby miał kontrast co najmniej 4,5:1 z tłem karty; zapisany kolor kierunku się nie zmienia. Nie kolorować całej karty według kierunku. Typ zajęć pozostaje neutralnym tekstem obok nazwy kierunku. Kolor kierunku zawsze występuje razem z jego nazwą, więc nie jest jedynym nośnikiem informacji.

Trwające zajęcia na „Dzisiaj” oraz na listach wybranego dnia w „Planie” mają poziomy gradient: 23% dopasowanego koloru kierunku po lewej, 9% przy 45% szerokości i zwykłe tło po prawej. Pod godzinami pokazują tekst „Teraz” o rozmiarze co najmniej 12 sp. Czytnik ekranu odczytuje tę etykietę w opisie karty. Wyróżnienie dotyczy faktycznej daty wystąpienia, od początku włącznie do końca wyłącznie, także przy zmianie daty i kolizji; odwołane terminy nie są trwające. Nie wyróżnia jutra ani innego wybranego dnia. Karty bez aktywnego terminu nie zmieniają wyglądu. Ekran odświeża stan na granicy minuty tylko na widoku pierwszoplanowym i po powrocie z tła.

Każda notatka to jeden wiersz: ikona i pełna treść, bez etykiety tekstowej i bez tła. Notatka do zajęć ma ikonę notatki w kolorze akcentu, a notatka do terminu ikonę kalendarza w kolorze zmiany; ten sam zapis obowiązuje w „Planie” dla każdego dnia. Jeśli istnieją oba rodzaje notatek, pokazać dwa osobne wiersze. Pełną nazwę rodzaju notatki czyta czytnik ekranu i pokazują pola w szczegółach terminu. Kolizja zachowuje pomarańczowy wiersz ostrzegawczy z ikoną i zakresem nakładania, a w drugiej linii nazwą drugich zajęć („Z: {nazwa}”, kilka nazw po przecinku).

Ikona stanu pod godzinami: odwołane (kalendarz z krzyżykiem, kolor błędu), zmienione lub przeniesione (kalendarz z ołówkiem, kolor zmiany), jednorazowe (cyfra 1 w kwadracie, kolor zajęć jednorazowych). Ikona nie ma własnego opisu, bo stan czyta opis całej karty. Odwołane zajęcia mają dodatkowo przekreśloną nazwę i pasek w kolorze błędu. Szczegóły terminu pokazują stan ikoną i słowem tylko dla terminu odwołanego, zmienionego, przeniesionego albo jednorazowego (termin jednorazowy zawsze ma „Jednorazowe”) i opisują zmianę: poprzednią i nową salę, poprzednie i nowe godziny albo datę bazową i nową datę. Zwykły termin nie ma wiersza stanu. Kolizję szczegóły pokazują tym samym wierszem ostrzegawczym co karta. Jedyną akcją główną szczegółów jest „Zmień termin” albo „Przywróć termin”; zapis notatek to akcje drugorzędne. „Przywróć termin” otwiera dialog „Przywrócić termin?” z treścią „Termin wróci do planu: {dzień tygodnia, data}, {od} - {do}.” (data i godziny z planu) oraz akcjami „Anuluj” i „Przywróć”. „Odwołaj termin” w menu jest dostępne dla każdego terminu zajęć cyklicznych, który nie jest odwołany, także zmienionego albo przeniesionego. Zwykły termin odwołuje się od razu, a zmieniony albo przeniesiony po dialogu „Odwołać zmieniony termin?” z treścią „Zmiana tego terminu zostanie usunięta, a termin będzie odwołany. Notatka do terminu zostanie.” i akcjami „Anuluj” oraz „Odwołaj” w kolorze błędu (decyzja użytkownika z 2026-10-14, I-101).

Karta musi zachować wspólne wyrównanie wierszy, poprawne zawijanie długich nazw i notatek, kontrast oraz czytelność przy szerokości 320 dp. Semantyka czytnika ekranu ma przekazywać godziny, nazwę, status („Odwołane”, „Zmienione”, „Jednorazowe”), kierunek, typ, tydzień A/B, metadane, kolizję i zakres każdej notatki w logicznej kolejności i pomijać puste części. Odwołanej karty nie przyciemnia się w całości: stan pokazują przekreślenie nazwy, ikona odwołania pod godzinami i pasek w kolorze błędu. Kolumna godzin ma co najmniej 48 dp i rośnie z rozmiarem czcionki, aby godzina nigdy nie była ucięta.

Przykładowy element:

```text
08:00–09:30
Programowanie
Laboratorium, Informatyka
Sala L204, dr Jan Kowalski
```

Po przekroczeniu północy ekran pokazuje plan nowego dnia przy ponownym otwarciu lub wznowieniu aplikacji. Odczyt aktualnej daty nie wymaga ciągłego działania aplikacji w tle.

## Ekran „Plan”

Ekran oferuje dwa równorzędne sposoby przeglądania planu: **Lista** i **Kalendarz**. Ostatnio wybrany sposób może być zapamiętany lokalnie. Ekran nie ma nagłówka treści; jego nazwę pokazuje zaznaczona pozycja paska nawigacji, a przełącznik widoku stoi na górze.

### Widok „Lista”

Widok listy na telefonie składa się z:

- wyboru dnia: poniedziałek–niedziela, z dwuliterowymi skrótami („Pn” do „Nd”) jak w nagłówku kalendarza;
- przesuwania między dniami gestem;
- przechodzenia między tygodniami oraz powrotu do bieżącego tygodnia;
- daty i oznaczenia A/B widocznego przy przeglądanym tygodniu;
- akcji „Zmień tydzień A/B”, z wyborem zakresu „Tylko ten tydzień” lub „Od tego tygodnia”; gdy filtr „Wszystkie” obejmuje kilka kalendarzy, wiersz tygodnia nie jest akcją i pokazuje „Wybierz kierunek w polu „Kierunek”, aby zmienić tydzień.”; gdy przeglądany dzień leży poza zakresem kalendarza, którego dotyczy wiersz, wiersz pokazuje samo „Poza semestrem”, bez źródła i bez tej podpowiedzi, i nie jest akcją (I-100); nazwa tygodnia stoi nad źródłem korekty, a przy dużej czcionce „Zmień” przechodzi do osobnej linii;
- pola wyboru „Kierunek” z opcją „Wszystkie” i poszczególnymi kierunkami, widocznego bez rozwijania dodatkowej sekcji;
- pola „Pokaż odwołane” pod polem „Kierunek”, nad nagłówkiem wybranego dnia; pole ma wspólny stan z polem w widoku „Kalendarz” (decyzja użytkownika z 2026-12-11, I-119);
- menu dnia: przytrzymanie dnia w wyborze dnia wybiera ten dzień i otwiera pod nim menu z datą dnia jako nagłówkiem oraz akcjami „Dodaj termin jednorazowy” i „Oznacz jako wolny”, które działają jak akcje pod nagłówkiem dnia w kalendarzu; w dniu, który lista pokazuje jako wolny, menu nie ma „Oznacz jako wolny”; dzień poza semestrem nie otwiera menu; czytnik ekranu dostaje akcję „Opcje dnia” (decyzja użytkownika z 2026-12-11, I-118);
- listy zajęć posortowanej według godziny;
- oznaczeń wykrytych kolizji;
- komunikatu pustego dnia: „Brak zajęć w tym dniu.” przy filtrze „Wszystkie” i „Brak zajęć w tym dniu dla wybranego kierunku.” przy wybranym kierunku; widok „Kalendarz” używa tych samych tekstów (decyzja użytkownika z 2026-10-14, I-100).

Plan uwzględnia aktualny semestr, automatyczne lub ręcznie skorygowane oznaczenie A/B, zmiany pojedynczych wystąpień oraz zajęcia jednorazowe. Ręcznie skorygowany tydzień jest wyraźnie oznaczony; użytkownik może usunąć korektę i wrócić do automatycznego wyniku. Trwające zajęcia wybranego dnia dostają takie samo wyróżnienie gradientem i etykietą „Teraz” jak na „Dzisiaj”; wybrana przyszła albo przeszła data pozostaje bez wyróżnienia.

### Widok „Kalendarz”

Widok kalendarza pokazuje jeden miesiąc i zawiera:

- przejście do poprzedniego i następnego miesiąca;
- powrót do bieżącej daty;
- oznaczenie zajęć w każdym dniu znacznikami w kolorze kierunku dopasowanym do kontrastu 3:1 z tłem: wypełniona kropka dla zwykłego terminu i pierścień dla terminu zmienionego lub przeniesionego; kolory stanów nie występują, bo mogłyby się pokryć z kolorem wybranym dla kierunku (decyzja z 2026-09-28); odwołany termin ma krzyżyk w kolorze kierunku, zawsze, także bez „Pokaż odwołane”, za znacznikami zajęć, które się odbywają (decyzja użytkownika z 2026-10-14, I-101); przy 1 do 3 znacznikach mają one 8 dp, przy 4 i 5 znacznikach 6 dp, a od 6 znaczników dzień pokazuje cztery znaczniki 6 dp i znak plus; liczba zajęć dnia i licznik w nagłówku wybranego dnia nadal liczą tylko zajęcia, które się odbywają, a opis dnia dla czytnika wymienia odwołane terminy ze słowem „odwołane”; pod siatką legenda z nazwami kierunków, pierścieniem „Zmieniony termin” i, gdy w miesiącu jest odwołany termin, krzyżykiem „Odwołany termin”;
- czytelne oznaczenie dni z odwołanymi, zmienionymi lub jednorazowymi zajęciami;
- wybór dnia i listę jego aktywnych zajęć pod kalendarzem;
- pole „Pokaż odwołane” pod legendą i obrysowaną akcję z ikoną plusa „Dodaj termin jednorazowy” pod nagłówkiem wybranego dnia, nad listą jego zajęć; obie są widoczne bez rozwijania, a akcja nie znika pod długą listą.

### Dni wolne

Decyzja użytkownika z 2026-10-09, reguły w `DOMAIN.md`, sekcja „Dni wolne”. Wygląd według makiet ze strony „Dni wolne (I-81, I-82)” w artefakcie „MAK: dni wolne”, zaakceptowanych 2026-10-11.

Krok pierwszy (I-81):

- dialog „Dodaj dni wolne” (przy edycji „Edytuj dni wolne”): pola „Od” i „Do”, które otwierają `DateRangePicker` z Material 3 (miesiące przewijane w pionie jak w komponencie; tytuł i nagłówek z datami z odstępem 24 dp, mieszczą się w jednej linii przy 320 dp; decyzja użytkownika z 2026-10-12); pole „Od” otwiera kalendarz z zaznaczonym całym zakresem, a dotknięty dzień zaczyna nowy zakres; pole „Do” otwiera kalendarz z zaznaczonym tylko początkiem, więc dotknięty dzień staje się końcem zakresu; wybór samego początku zachowuje koniec, jeśli nie jest przed nowym początkiem; pole „Nazwa (opcjonalnie)” i checkboxy „Kalendarze” z nazwami kierunków każdego kalendarza, domyślnie wszystkie kalendarze semestru; przy jednym kalendarzu checkboxów nie ma; pod polami tylko liczba dni, na przykład „1 dzień” albo „12 dni”, bo zasadę dni wolnych opisuje ekran „Dni wolne” (decyzja użytkownika z 2026-10-12); akcje „Anuluj” i „Zapisz”;
- jeden zapis tworzy ten sam zakres w każdym wybranym kalendarzu; zakresy o tej samej nazwie i datach są na ekranie „Dni wolne” jedną kartą, a edycja i usuwanie dotyczą całej karty (decyzja użytkownika z 2026-10-11);
- pola „Od” i „Do” stoją obok siebie, gdy każde mieści datę w jednej linii przy bieżącej skali czcionki, a w węższym dialogu, czyli na telefonie, jedno pod drugim (decyzja użytkownika z 2026-10-14, I-103);
- wejście z kalendarza „Planu”: akcja „Oznacz jako wolny” pod nagłówkiem wybranego dnia, obok „Dodaj termin jednorazowy”, otwiera dialog z tym dniem jako zakresem; w dniu, który widok pokazuje już jako wolny (z banerem), akcji nie ma (I-100);
- wejście z konfiguracji semestru: wiersz „Dni wolne” pod „Korekty tygodni” z liczbą zakresów i dni (na przykład „2 zakresy, 11 dni”, bez dni wolnych „Brak”) otwiera ekran „Dni wolne”: zdanie „W dni wolne zajęcia cykliczne się nie odbywają. Terminy jednorazowe i przeniesione zostają.”, obrysowana akcja „Dodaj dni wolne”, pod nią z odstępem 8 dp akcja „Dodaj święta ustawowe” (I-82) i, 16 dp niżej, karty z nazwą (bez nazwy „Dni wolne”), datami („Czwartek, 12 lis 2026” albo „23 gru 2026 - 1 sty 2027, 10 dni”), kalendarzami („Kalendarz: …” albo „Kalendarze: …”) i akcjami „Edytuj” oraz „Usuń” z potwierdzeniem;
- „Dzisiaj” w dniu wolnym ma w karcie podsumowania nagłówek „Dzień wolny”, a w sekcji „Zajęcia” baner z nazwą (bez nazwy „Dzień wolny”), zakresem dat i zdaniem „Zajęcia cykliczne się nie odbywają.”, nad zajęciami jednorazowymi i przeniesionymi, jeśli są;
- kalendarz „Planu” wyróżnia dni wolne tłem łączącym kolejne dni w pas, bez znaczników pominiętych zajęć, a legenda ma pozycję „Dzień wolny”; lista pokazuje w takim dniu baner „Dzień wolny: {nazwa}” ze zdaniem „Zajęcia cykliczne się nie odbywają.”;
- widget pokazuje „Dzień wolny” i nazwę z datą końca zakresu (na przykład „Przerwa świąteczna, do 1 sty”); gdy w dniu wolnym są terminy jednorazowe albo przeniesione, widget pokazuje nad nimi jeden wiersz „Dzień wolny: {nazwa, do daty}” albo samo „Dzień wolny” (decyzja użytkownika z 2026-10-20).

Krok drugi (I-82):

- obrysowana akcja „Dodaj święta ustawowe” pod „Dodaj dni wolne” otwiera dialog „Święta ustawowe”: zdanie „Święta w czasie semestru, {od} - {do}.” (decyzja użytkownika z 2026-10-12), checkboxy świąt z nazwą i datą (domyślnie zaznaczone; święto, które jest już dniem wolnym, jest wyłączone z dopiskiem „Już w „{nazwa}””), linia „Kalendarze: …” i akcje „Anuluj” oraz „Dodaj {n} dni”, gdzie {n} to suma dni zaznaczonych pozycji; każde zaznaczone święto staje się jednodniowym dniem wolnym z nazwą święta we wszystkich kalendarzach semestru; daty ruchome liczone lokalnie; Wigilia, oba dni Bożego Narodzenia i Nowy Rok są jedną pozycją „Przerwa świąteczna” od 24 grudnia do 2 stycznia z opisem zakresu („24 gru 2026 - 2 sty 2027, 10 dni”), która zapisuje się jako jeden zakres; zakres jest przycinany do semestru i pomijany, gdy w semestrze nie ma żadnego z tych świąt; pozycja jest wyłączona, gdy w każdym kalendarzu dzień wolny obejmuje cały jej zakres (decyzja użytkownika z 2026-10-12);
- w dialogu dni wolnych, gdy wybrano obie daty, także dla jednego dnia (decyzja użytkownika z 2026-10-12), pole „Po przerwie zacznij od tygodnia” z opcjami „Bez zmiany” (domyślnie), „Tydzień A” i „Tydzień B”; przy A albo B pod polem zdanie „Od {data} tydzień {A/B}, potem na zmianę. Powstanie korekta „Od tego tygodnia”.”, a zapis tworzy tę korektę (`DOMAIN.md`, sekcja „Dni wolne”).

Kalendarz pokazuje wynik `ScheduleResolver`, dlatego musi być zgodny z ekranem „Dzisiaj”, listą planu i widgetem. Odwołane zajęcia mogą pozostać widoczne jako przekreślone tylko wtedy, gdy użytkownik włączy opcję „Pokaż odwołane”. Lista odwołanych terminów pochodzi z domeny (`cancelledOccurrences`), stosuje ten sam filtr kierunku co plan i pomija odwołania z dni, w które zajęcia po edycji już się nie odbywają. Licznik zajęć dnia liczy tylko zajęcia, które się odbywają. Domyślnie kalendarz pokazuje plan aktywny.

## Dodawanie i edycja zajęć

W szczegółach terminu zajęć cyklicznych „Zmień termin” otwiera dialog „Zakres edycji”. „Tylko ten termin” otwiera dialog edycji wystąpienia. „Od wybranej daty” otwiera formularz zajęć z podaną datą graniczną i zachowuje wcześniejsze terminy. „Cała seria” otwiera formularz dla całego wybranego wpisu, także gdy jest częścią wcześniejszego podziału. Po zapisaniu edycji od daty aplikacja zamyka formularz, szczegóły terminu i ekran „Terminy przedmiotu” i wraca do ekranu, z którego je otwarto („Plan” albo „Dzisiaj”). Tak samo działa zapis całej serii albo zajęć jednorazowych, który usunął otwarty termin. Jeśli termin został, aplikacja wraca do jego szczegółów.

Dla zmienionych, przeniesionych i odwołanych terminów dialog zakresu jest dostępny w menu „Edytuj zajęcia”, a akcją główną pozostaje „Przywróć termin”. Gdy termin jest przeniesiony, dialog pokazuje datę z planu jako granicę edycji. Przy odwołanym terminie dostępne są oba zakresy serii. W przypadku zajęć jednorazowych „Edytuj zajęcia” od razu otwiera formularz (I-114).

Tytuł „Dodaj zajęcia” albo „Edytuj zajęcia” jest w górnym pasku; treść zaczyna się krótkim opisem. Formularz kończą akcje „Dodaj do planu” (przy edycji „Zapisz zajęcia”) i „Anuluj”.

Formularz powinien zawierać:

### Podstawowe dane

- nazwa przedmiotu;
- typ: wykład, ćwiczenia, laboratorium, projekt, seminarium, egzamin, zaliczenie lub inne; „Egzamin” i „Zaliczenie” stoją przed „Inne” (decyzja użytkownika z 2026-10-19, I-104) i są na liście zawsze; egzamin i zaliczenie są zawsze jednorazowe, więc przy nich formularz nie ma pola „Powtarzanie”, tylko „Data zajęć”; wybór innego typu przywraca pole „Powtarzanie” z wartością sprzed egzaminu albo zaliczenia (decyzje użytkownika z 2026-10-20, I-110); zapis zajęć cyklicznych z typem „Egzamin” albo „Zaliczenie”, możliwy tylko z odtworzonego szkicu starszej wersji, pokazuje przy polu „Typ” błąd „{typ} może być tylko zajęciami jednorazowymi.”; kolokwia i terminy projektów użytkownik wpisuje w notatki do terminu;
- kierunek;
- prowadzący.

### Termin

- dzień tygodnia, tylko przy powtarzaniu co tydzień, tydzień A i tydzień B; przy „Jednorazowo” jego miejsce, nad godzinami, zajmuje pole „Data zajęć”, a dzień tygodnia wynika z daty; zmiana z „Jednorazowo” na zajęcia cykliczne ustawia dzień tygodnia z wybranej daty (decyzje użytkownika z 2026-10-20, I-110);
- godzina rozpoczęcia;
- godzina zakończenia;
- powtarzanie: co tydzień, tydzień A, tydzień B lub jednorazowo; bez tego pola przy egzaminie i zaliczeniu;
- konkretna data, gdy zajęcia są jednorazowe (w miejscu dnia tygodnia).

Formularz ogranicza zajęcia do jednego dnia kalendarzowego. Godzina zakończenia musi być późniejsza od rozpoczęcia; zajęcia przechodzące przez północ są odrzucane.

### Lokalizacja i dodatkowe dane

- sala;
- budynek;
- grupa - pole opcjonalne;
- notatka do zajęć - opcjonalna, wspólna dla każdego wystąpienia tego wpisu;
- notatka do terminu - opcjonalna, przypięta do jednego terminu zajęć; po przeniesieniu terminu jest widoczna razem z nim w nowej dacie.

Podczas dodawania notatki użytkownik wybiera zakres: „Do tych zajęć” albo „Tylko do tego terminu”. Notatkę do konkretnego wystąpienia można dodać z ekranu szczegółów zajęć na ekranie „Dzisiaj” lub „Plan”. Jeśli istnieją oba typy, aplikacja pokazuje je osobno i nie nadpisuje notatki wspólnej.

Prowadzący jest opcjonalnym tekstem zapisanym przy zajęciach. Aplikacja nie prowadzi osobnej bazy prowadzących. Formularz powinien walidować, że nazwa, kierunek, godzina rozpoczęcia i zakończenia są uzupełnione, a godzina zakończenia jest późniejsza od rozpoczęcia. Zajęcia przechodzące przez północ są nieprawidłowe.

Jeśli edycja dnia, cyklu, daty albo kierunku sprawia, że zmiany terminów lub notatki do terminów przestaną być widoczne, formularz przed zapisem pokazuje dialog „Część danych przestanie być widoczna” z ich liczbą oraz akcjami „Anuluj” i „Zapisz”. Dane zostają zachowane (`DOMAIN.md`). Zmiana samych godzin, sali ani nazwy nie wywołuje dialogu.

Plan pobrany z Dysku Google nie zastępuje danych, dopóki otwarty jest formularz planu, dialog usuwania semestru albo ekran podglądu z niezapisanym szkicem lub otwartym potwierdzeniem. Przy połączonym koncie ostrzeżenie importu JSON dodaje, że zaimportowany plan trafi też na Dysk Google i na pozostałe połączone telefony. Aplikacja zastosuje go po zamknięciu formularza (`SYNC.md`, „Przebieg synchronizacji”).

Po usunięciu zajęć aplikacja powinna wymagać potwierdzenia. Edycja i usuwanie muszą aktualizować widget.

Wyjście z formularza bez zapisu (systemowy gest wstecz, strzałka w górnym pasku albo „Anuluj”) poprzedza dialog „Odrzucić zmiany?” z treścią „Wpisane dane nie zostaną zapisane.” i akcjami „Anuluj” oraz „Odrzuć” w kolorze błędu, tylko gdy któreś pole po pominięciu spacji na początku i końcu różni się od stanu z chwili otwarcia formularza. Stanem otwarcia jest pusty formularz, formularz z datą wybraną w kalendarzu albo dane edytowanych zajęć, więc samo otwarcie i wyjście, wpisanie samych spacji ani powrót do pierwotnej wartości nie wywołują dialogu. Ta sama reguła dotyczy dialogu „Edytuj ten termin” w szczegółach terminu: zamknięcie gestem wstecz albo dotknięciem poza dialogiem pyta, gdy data, godziny albo sala różnią się od wartości z chwili otwarcia, a „Anuluj” zamyka dialog bez pytania (decyzja użytkownika z 2026-10-14, I-102).

### Dodawanie kilku zajęć

Ekran „Dodaj kilka zajęć” służy do przepisania harmonogramu, na przykład z PDF (decyzja użytkownika z 2026-12-22, I-121). Otwiera go akcja „Dodaj kilka zajęć” w formularzu „Dodaj zajęcia” otwartym bez daty oraz w kroku „Dodaj zajęcia” kreatora dla aktywnego semestru.

- na górze są „Kierunek” i „Powtarzanie”; zachowują wartość dla następnych zajęć, a każde zajęcia na liście pamiętają wartości, z którymi je dodano;
- formularz ma pola: nazwa, typ, dzień tygodnia albo „Data zajęć”, „Od”, „Do” i „Sala”, a pod „więcej opcji” prowadzącego, budynek i grupę; reguły i komunikaty błędów są takie same jak w formularzu zajęć;
- „Egzamin” i „Zaliczenie” trafiają na listę jako jednorazowe bez zmiany pola „Powtarzanie”, a pod tym polem jest wtedy tekst „{typ} będzie zajęciami jednorazowymi.”;
- „Dodaj do listy” czyści nazwę, godziny, salę i pola dodatkowe, zostawia typ oraz dzień i ustawia kursor w nazwie;
- lista „Do zapisania ({N})” pod formularzem jest podglądem: najpierw zajęcia cykliczne od poniedziałku do niedzieli, potem jednorazowe według daty; dotknięcie wiersza wczytuje go do formularza z akcjami „Zapisz zmiany” i „Anuluj edycję”, a ikona kosza usuwa go po potwierdzeniu;
- „Zapisz {N} zajęć” zapisuje wszystko w jednej transakcji albo nic; błąd zostawia listę i pokazuje „Nie udało się zapisać zajęć.”;
- jeśli w formularzu są wpisane, niedodane zajęcia, zapis poprzedza dialog „W formularzu są niedodane zajęcia” z akcjami „Wróć” i „Zapisz bez nich”;
- wyjście z niepustą listą albo wpisanymi danymi pokazuje „Odrzucić zmiany?”;
- lista i formularz przetrwają obrót ekranu i zamknięcie aplikacji przez system, bo użytkownik przełącza się do pliku z planem;
- po zapisie aplikacja wraca do ekranu sprzed formularza zajęć albo do kreatora; formularz „Dodaj zajęcia” z wpisanymi danymi zostaje otwarty.

## Terminy przedmiotu

W szczegółach terminu, między danymi a notatkami, akcja „Wszystkie terminy” otwiera ekran „Terminy przedmiotu” (decyzja użytkownika z 2026-12-22, I-120). Ten sam ekran otwiera dotknięcie przedmiotu na ekranie „Wszystkie zajęcia” w konfiguracji semestru (I-122). Ekran pokazuje wszystkie terminy przedmiotu (`DOMAIN.md`, „Przedmiot”) w aktywnym semestrze, a po otwarciu z konfiguracji w semestrze, który jest w niej otwarty.

- nagłówek nad listą nie przewija się: nazwa przedmiotu, kierunek w swoim kolorze, pasek minionych terminów, „Pozostałe terminy: {N} z {M}” i pole „Typ” z opcją „Wszystkie”; pola nie ma, gdy przedmiot ma jeden typ zajęć;
- liczby i pasek dotyczą wybranego typu i pomijają odwołane terminy; termin należy do pozostałych do swojego końca; gdy wszystkie terminy są odwołane, paska nie ma; czytnik ekranu pomija pasek, bo to samo mówią liczby;
- terminy są pogrupowane pod nagłówkami miesięcy; nagłówek bieżącego miesiąca listy zostaje u góry podczas przewijania, bo wiersz podaje tylko dzień;
- wiersz ma po lewej kolumnę daty z numerem dnia i skrótem dnia tygodnia, a po prawej godziny, typ (tylko przy „Wszystkie”), salę oraz ikonę i nazwę stanu; przeniesiony termin podaje też pierwotną datę (wariant A, decyzja użytkownika z 2026-12-22);
- najbliższy termin, który nie jest odwołany, ma neutralne tło i podpis „Najbliższy termin”, a podczas zajęć „Teraz”; czytnik ekranu czyta ten podpis na początku;
- minione terminy mają przygaszony tekst, a czytnik ekranu czyta przy nich „minione”;
- lista otwiera się na najbliższym terminie, który nie minął i nie jest odwołany, a gdy wszystkie minęły, na końcu; powrót ze szczegółów zachowuje miejsce na liście;
- dotknięcie wiersza otwiera szczegóły terminu; „Wszystkie terminy” w szczegółach otwartych z listy wraca do tej listy;
- w nieaktywnym semestrze i dla kierunku ukrytego na telefonie lista jest tylko podglądem, a wierszy nie da się dotknąć, bo szczegóły i edycja działają na widocznym planie aktywnego semestru (decyzja użytkownika z 2026-12-22 o nieaktywnym semestrze, I-122);
- jeśli termin, od którego otwarto listę, przestał istnieć, gdy zasłaniał go inny ekran, „Wstecz” z listy pomija jego szczegóły;
- terminów cyklicznych z dni wolnych nie ma na liście, bo nie ma ich w planie;
- przedmiot bez terminów pokazuje „Ten przedmiot nie ma już terminów w planie.”.

## Widget

Widget pokazuje dzisiejsze zajęcia bez otwierania aplikacji.

### Mały widget

Pokazuje datę oraz jedno lub dwa najbliższe zajęcia, np. godzinę, nazwę, kierunek i salę.

### Duży widget

Pokazuje pełną listę dzisiejszych zajęć z godzinami, kierunkami, salami i opcjonalnie prowadzącymi.

Kliknięcie widgetu otwiera ekran „Dzisiaj”.

Widget powinien otrzymywać żądanie odświeżenia po:

- zmianie danych planu;
- dodaniu, edycji lub usunięciu zajęć;
- zmianie semestru, kierunku lub korekty tygodnia A/B;
- zmianie rozmiaru albo konfiguracji widgetu;
- okresowym sygnale systemu jako zabezpieczeniu przy zmianie daty.

System może opóźnić odświeżenie po północy. Widget nie obiecuje zmiany dokładnie o 00:00; przy każdym odświeżeniu odczytuje aktualną datę i aktywny plan. Nie należy używać ciągłego serwisu w tle, dokładnych alarmów ani odświeżania co minutę. Ten sam przybliżony alarm bez wybudzania odświeża widget na początku i końcu dzisiejszych zajęć, aby „Teraz” pojawiało się i znikało razem z zajęciami (decyzja użytkownika z 2026-11-12, I-112). Wystąpienie trwające w chwili odświeżenia pokazuje „Teraz” i poziomy gradient koloru kierunku. Ten wiersz jest wyjątkiem od ogólnej zasady zakazu gradientu widgetu (decyzja użytkownika z 2026-11-11, I-112). Układ musi dostosować liczbę widocznych zajęć do faktycznego rozmiaru widgetu.

### Układ i zachowanie widgetu

Zmiany mają poprawić hierarchię informacji, czytelność i wykorzystanie dostępnego miejsca. Widget zachowuje jasne tło, wysoki kontrast i prosty układ. Nie dodawać zdjęć, gradientów, cieni ani ozdobnych ikon.

#### Nagłówek i wiersze zajęć

1. Pokazać datę jako główny tekst nagłówka o rozmiarze 16 sp.
2. Pokazać tydzień A/B jako małą etykietę z delikatnym tłem.
3. Umieścić liczbę zajęć obok etykiety tygodnia albo wyrównać ją do prawej strony nagłówka.
4. Dodać do wiersza zajęć wąski pasek w kolorze kierunku. Zachować tekstową nazwę kierunku, ponieważ kolor nie może być jedynym nośnikiem informacji.
5. Użyć stałej kolumny czasu. Obok niej pokazać nazwę zajęć oraz osobny wiersz metadanych z salą i prowadzącym.
6. Pokazać kolizję jako krótki wiersz ostrzegawczy o czytelnym kontraście. Notatkę pokazać jak na karcie w aplikacji: osobny wiersz z ikoną i treścią, bez etykiety tekstowej i tła. Notatka do zajęć używa ikony notatki, a notatka do terminu ikony kalendarza.
7. Oddzielić zajęcia subtelnymi separatorami. Nie umieszczać każdego zajęcia w osobnej karcie.
8. Dopasować tło do systemowego promienia widgetów Androida.

#### Układ responsywny

1. Traktować widget jako kompaktowy, gdy ma mniej niż 240 dp szerokości albo mniej niż 160 dp wysokości.
2. W wariancie kompaktowym pokazać przewijaną listę dzisiejszych zajęć. Pokazać nazwę, czas i salę, pominąć prowadzącego oraz ikonę notatki, ale zachować alert kolizji.
3. Jeśli wariant kompaktowy nie mieści wszystkich zajęć, użyć przewijanej listy zamiast tekstu „Jeszcze {liczba}”.
4. W wariancie rozszerzonym pokazać przewijaną listę dzisiejszych zajęć wraz z salą, prowadzącym, kolizją oraz treścią notatek. Jeśli istnieją oba rodzaje notatek, pokazać dwa osobne wiersze.
5. Wiersze powinny wykorzystać pełną szerokość widgetu. Wariant rozszerzony ma używać większych odstępów i pełniejszych metadanych, a nie tylko zwiększać wysokość listy.
6. Ograniczać prowadzącego i lokalizację wielokropkiem. Nie ucinać czasu. Nazwa zajęć może zająć dwa wiersze, jeśli pozwala na to wysokość wariantu.
7. Ograniczyć maksymalny rozmiar widgetu do 360 na 420 dp, aby launcher nie tworzył nadmiernie pustego układu.
8. Dodać statyczny podgląd używany przez systemowy wybór widgetów.

#### Zachowanie i odświeżanie

1. Zachować kliknięcie całego widgetu i każdego wiersza prowadzące do ekranu „Dzisiaj”. Nie dodawać osobnych akcji w tej wersji.
2. Ustawić `updatePeriodMillis` na 60 minut. Natychmiastowe odświeżanie po zmianie danych nadal realizować przez obserwację Room.
3. Przy każdym odświeżeniu pobierać bieżącą datę przez `Clock` i używać wspólnego `ActivePlanProvider`.
4. Sprawdzić zimny i ciepły start po kliknięciu widgetu. Trasa docelowa nie może zależeć od ekranu otwartego wcześniej w aplikacji.
5. Nie gwarantować aktualizacji dokładnie o północy i nie dodawać dokładnych alarmów ani stałego procesu w tle.

#### Odbiór

Na launcherze Androida 12 lub nowszego sprawdzić:

- mały, duży i pośredni rozmiar oraz zmianę rozmiaru w obu osiach;
- jasny i ciemny motyw;
- brak semestru, pusty dzień, jedno i wiele zajęć;
- długą nazwę zajęć, sali oraz prowadzącego;
- kolizję i notatkę;
- odświeżenie po zmianie danych bez ponownego dodawania widgetu;
- otwarcie ekranu „Dzisiaj” po zimnym i ciepłym starcie.

Kryterium zakończenia: żaden wariant nie ucina czasu, nie nakłada tekstów i nie wymaga koloru do zrozumienia informacji. Duży wariant wykorzystuje dodatkowe miejsce na pełniejsze metadane i czytelniejsze odstępy.

### Wygląd widgetu

Zmiana ma poprawić hierarchię i atrakcyjność widgetu bez zwiększania liczby informacji ani pogarszania czytelności. Ostateczne odcienie, odstępy i gęstość zatwierdzić po porównaniu na launcherze w jasnym i ciemnym motywie.

1. Wydzielić nagłówek subtelnie odmiennym neutralnym tłem. Data pozostaje informacją główną. W drugim wierszu pokazać zwykły tekst „Tydzień A/B, {liczba zajęć}” oraz czerwony tekst liczby kolizji, gdy liczba jest większa od zera. Widget nie używa pilli (decyzja z 2026-09-28, zastępuje wcześniejszy wariant z pillami tygodnia i kolizji).
2. Zachować spokojne neutralne tło całego widgetu i zaokrąglony kontener. Nie tworzyć osobnej pełnej karty dla każdego wpisu, ponieważ ograniczałoby to miejsce na plan.
3. Połączyć pionowy pasek kierunku z wizualną linią czasu. Dopuszczalna jest mała kropka przy początku przedziału i cienka linia w pełnym kolorze kierunku. Czas pozostaje w stałej kolumnie i nie może być ucinany.
4. Nazwę kierunku oznaczyć jego kolorem, jako krótki kolorowy tekst. Nazwa zawsze towarzyszy kolorowi.
5. Rozdzielić kierunek od lokalizacji. W pierwszym wierszu metadanych pokazać kierunek, w następnym najważniejszą lokalizację. Prowadzącego pokazywać tylko w wariantach, w których mieści się bez wypierania czasu, nazwy, kierunku, sali lub kolizji.
6. Zmniejszyć wizualny ciężar kolizji przy zajęciach. Zamiast dużego bloku użyć jasnego pomarańczowego tła ostrzegawczego z cienkim pomarańczowym paskiem, w tych samych kolorach co wiersz kolizji na karcie w aplikacji, i jednej linii „Kolizja {zakres}” albo „Kolizje: {zakresy}”, a przy kolizji bez nakładania „Bez przerwy o {godzina}” albo „Przerwa {N} min o {godzina}” (I-80). Kolor błędu nie występuje, bo kolizja nie jest winą użytkownika (`ARCHITECTURE.md`). Widget nie pokazuje nazwy drugich zajęć, bo ma mało miejsca; nazwę pokazują karta i szczegóły terminu w aplikacji (decyzja użytkownika z 2026-09-28). Zakres musi pozostać dostępny bez polegania na kolorze.
7. Separator renderować wyłącznie między zajęciami. Wewnątrz wpisu budować hierarchię przez odstępy, wagę tekstu i role kolorów.
8. Wiersz aktualnie trwającego wystąpienia pokazuje „Teraz” i poziomy gradient koloru kierunku. Wspólna reguła czasu sprawdza datę wystąpienia, początek włącznie, koniec wyłącznie i pomija odwołane terminy. Nie wyróżniać najbliższych przyszłych zajęć. Zakończone zajęcia można lekko przygasić. Stan wynika z czasu wstrzykniętego `Clock` przy odświeżeniu; alarm widgetu odświeża go na granicach zajęć (`nextPlanRefresh`).
9. Zachować role kolorów: kolor kierunku dla gradientu, osi czasu i nazwy kierunku, pomarańczowy kolor ostrzeżenia dla alertu kolizji, taki sam jak na karcie zajęć w aplikacji, i czerwony dla liczby kolizji w nagłówku (decyzja użytkownika z 2026-09-28, `ARCHITECTURE.md`), niebieski lub indygo dla tygodnia A/B oraz neutralny dla godzin, lokalizacji, prowadzącego i zakończonych zajęć.
10. Dla każdego progu rozmiaru ustalić jawnie widoczne metadane, maksymalną liczbę linii oraz obecność stanu „Teraz”. Nie polegać na przypadkowym przycinaniu przez `RemoteViews`.

Odbiór na launcherze obejmuje mały, pośredni i duży rozmiar, oba motywy, brak kolizji, jedną i kilka kolizji, długie nazwy, trwające i zakończone zajęcia oraz brak danych.

Kryterium zakończenia: użytkownik najpierw odczytuje datę, czas i nazwę zajęć, następnie kierunek oraz lokalizację, a dopiero później szczegóły kolizji. Żaden wariant nie ucina czasu, nie wymaga koloru do zrozumienia stanu ani nie oddaje kolizji większej powierzchni niż podstawowym informacjom o zajęciach.

## Ustawienia i dane

Główny ekran ustawień ma służyć do szybkiego odczytu i przejścia do właściwego obszaru. Nie umieszczać na nim rozbudowanych formularzy, list zarządzania ani rozwijanych bloków. Topbar „Ustawienia” jest jedynym nagłówkiem strony. Usunąć lokalną etykietę „USTAWIENIA”, nagłówek „Semestry i wygląd” oraz opis powtarzający zakres ekranu.

Ekran główny dzieli ustawienia na sekcje:

1. „Plan”:
   - wybór aktywnego semestru, ponieważ wpływa na ekrany, widget i powiadomienia;
   - pozycja „Zarządzaj semestrami” prowadząca do osobnego ekranu;
   - pozycja „Kierunki” prowadząca do listy globalnych kierunków.
2. „Wygląd”:
   - pozycja „Motyw” z bieżącą wartością „Systemowy”, „Jasny” albo „Ciemny”; dopóki jest to jedyne ustawienie wyglądu, wybór może pozostać na ekranie głównym;
   - przełącznik „Pokazuj jutrzejszy plan wieczorem”, domyślnie włączony (I-111).
3. „Powiadomienia”:
   - pozycja „Powiadomienia” (decyzja użytkownika z 2026-10-11, I-97) z liczbą włączonych rodzajów powiadomień: „Wszystkie włączone”, „Włączone: 2 z 4” albo „Wyłączone”; godzina i wyprzedzenie są tylko na ekranie „Powiadomienia”;
   - gdy włączony jest co najmniej jeden rodzaj, a system blokuje powiadomienia, drugi wiersz podsumowania pokazuje „Zablokowane przez system”;
   - pozycja prowadzi do osobnego ekranu ustawień powiadomień.
4. „Dane”:
   - pozycja „Kopia zapasowa i import” prowadząca do osobnego ekranu danych;
   - pozycja „Synchronizacja Google” z podsumowaniem „Wyłączona”, adresem konta albo „Wymaga działania”, prowadząca do osobnego ekranu. Bez konta ekran wyjaśnia, gdzie trafi plan, i ma akcję „Połącz konto Google”. Po połączeniu pokazuje konto, czas ostatniej synchronizacji, komunikat wymagający działania (z akcją „Połącz ponownie” albo „Wybierz wersję”), akcje „Synchronizuj teraz” i „Wyłącz synchronizację” oraz listę „Poprzednie wersje” z eksportem do JSON. Wybór wersji pokazuje dla telefonu i Dysku datę ostatniej zmiany („Zmieniony dziś o 12:20”, bez danych „Data zmiany nieznana”). Gdy aplikacja zna wspólny plan z ostatniej synchronizacji, dialog pokazuje „Co się różni (N)” z trzema pierwszymi różnicami (nazwa zajęć albo wpisu, co się zmieniło, wartość na telefonie i na Dysku) i akcję „Wybierz zmiany”; bez wspólnego planu pokazuje liczbę kierunków, semestrów i zajęć po obu stronach. Ekran „Wybierz zmiany” listuje wszystkie różnice z wyborem „Telefon” albo „Dysk” przy każdej; zajęcia zmienione na obu telefonach mają osobny wybór przy każdym zmienionym polu, na przykład sala z Dysku i notatka do zajęć z telefonu; domyślnie nic nie jest wybrane, licznik „Wybrano X z N” i „Zapisz plan” są aktywne dopiero przy pełnym wyborze. Wybory, które się wykluczają, pokazują komunikat błędu i obramowanie dotkniętych pozycji. Zapis zachowuje obie poprzednie wersje w „Poprzednie wersje” i wysyła wynik na Dysk (decyzja użytkownika z 2026-10-08, I-76, I-77). Wyłączenie pyta, czy zachować kopię na Dysku.
5. „Aktualizacje”:
   - wiersz „Sprawdź aktualizacje” uruchamia ręczne sprawdzenie i przed pierwszym sprawdzeniem nie ma drugiej linii, a potem pokazuje w niej wynik: „Sprawdzanie...”, „Masz najnowszą wersję”, „Dostępna wersja {wersja}”, „Wymaga nowszego Androida” albo „Nie udało się sprawdzić”; w trakcie sprawdzania wiersz jest nieaktywny;
   - gdy jest dostępna wersja albo trwa lub zakończyło się jej pobieranie, pod nim pojawia się wiersz „Aktualizacja do {wersja}” z ikoną przejścia, prowadzący do ekranu „Aktualizacja”; wynik sprawdzenia nie otwiera tego ekranu sam;
   - wiersz z przełącznikiem „Sprawdzaj przy uruchomieniu” i jednym zdaniem opisu pod nazwą.
6. „O aplikacji”:
   - zwarty wiersz pokazuje zainstalowaną wersję i prowadzi do ekranu „O aplikacji”.

Sekcje umieścić w neutralnych kontenerach i rozdzielić odstępem 16 dp. Wiersze tej samej sekcji mogą używać subtelnych separatorów. Każdy wiersz pokazuje nazwę, bieżącą wartość lub krótkie podsumowanie i ikonę przejścia, jeśli otwiera ekran podrzędny. Wiersz bez wartości do podsumowania, na przykład „Kierunki” albo „Kopia zapasowa i import”, pokazuje samą nazwę; opis nie powtarza nazwy innymi słowami. Ikony Material są pomocnicze i nie zastępują tekstu. Nie nadawać wszystkim pozycjom wagi przycisku głównego. Wiersze z akcją sięgają krawędzi karty, więc podświetlenie po naciśnięciu obejmuje cały wiersz; tekst ma 16 dp marginesu poziomego i 12 dp pionowego, a wiersz co najmniej 56 dp wysokości. Pola wyboru w tej samej karcie zachowują ten sam margines.

Ekran „Semestry” zawiera listę semestrów, wybór aktywnego, konfigurację, usuwanie i akcję „Dodaj semestr”. Układ od góry (decyzja użytkownika z 2026-09-28): pole wyboru aktywnego semestru; pod polem tekst pomocniczy „Konfiguracja przypisań, kalendarzy i korekt należy do wybranego semestru.” (decyzja użytkownika z 2026-10-12: komunikat w osobnej karcie nie pasował do reszty aplikacji; bez semestrów nie ma pola ani tekstu); nagłówek „Lista semestrów”; obrysowany przycisk z ikoną plusa „Dodaj semestr”; karty semestrów z akcjami „Konfiguruj” i „Usuń” oraz oznaczeniem „Aktywny” przy aktywnym semestrze, bo przy przewiniętej liście pole wyboru znika z ekranu. Pod nazwą karta ma wiersze z ikoną po lewej i tekstem, który zawija się pod tekstem, nie pod ikoną (decyzja użytkownika z 2026-10-11, I-96): ikona kalendarza z zakresem dat wspólnego kalendarza semestru (kalendarz o najniższym identyfikatorze), ikona kierunku z nazwami kierunków po przecinku („Brak kierunków”, gdy semestr ich nie ma) i ikona listy z liczbą zajęć. Aktywny semestr ma wszystkie trzy wiersze, a przy datach dopisek „, pierwszy tydzień A” albo „B”. Nieaktywny semestr ma tylko wiersz dat, a semestr bez kalendarza żadnego. Daty mają rok: „7 wrz 2026 - 14 lut 2027”, a gdy oba końce są w tym samym roku, rok stoi raz: „22 lut - 15 cze 2027”. Wiersz „Zarządzaj semestrami” na głównym ekranie ustawień pokazuje daty aktywnego semestru w tym samym formacie. Kolejność kart i opcji pola „Aktywny semestr”: aktywny na górze, pozostałe według daty początku wspólnego kalendarza od najnowszego, semestry bez kalendarza na końcu. Konfiguracja przypisań kierunków, wspólnych lub osobnych kalendarzy i korekt A/B pozostaje częścią przepływu wybranego semestru. Otwarcie konfiguracji nie zmienia aktywnego semestru, a powrót z ekranów „Kierunki”, „Wszystkie zajęcia”, „Kalendarze” i „Korekty tygodni” zachowuje niezapisane zmiany nazwy i dat. Lista globalnych kierunków i kolorów jest dostępna z sekcji „Plan” ustawień. Usunięcie kierunku z semestru wymaga potwierdzenia w dialogu, który podaje liczbę usuwanych zajęć i informuje, że znikną też ich notatki i zmiany terminów, a kierunek zostanie w innych semestrach. Usunięcie korekty tygodnia i nieużywanego kalendarza też wymaga potwierdzenia w dialogu z akcją „Usuń” w kolorze błędu. Wszystkie potwierdzenia usunięcia, także semestru w ustawieniach i zajęć w szczegółach terminu („Usuń zajęcia”), używają tego samego dialogu: tytuł, treść, przycisk tekstowy „Anuluj” i akcja usuwająca w kolorze błędu, zablokowane w trakcie usuwania (I-59). Dialog usunięcia semestru podaje jego nazwę: „Usunięcie semestru „{nazwa}” usunie jego plan i dane. Tej operacji nie można cofnąć.” (decyzja użytkownika z 2026-10-14, I-103). W formularzu korekty można wybrać dowolny dzień z zakresu wybranego kalendarza (I-100); aplikacja zapisuje poniedziałek jego tygodnia i pokazuje pod polem „Korekta obejmuje tydzień od poniedziałku {data}.”. „Dodaj semestr” nie jest główną akcją całych ustawień.

Konfiguracja semestru ma pod wierszem „Kierunki” wiersz „Wszystkie zajęcia” z liczbą przedmiotów, na przykład „5 przedmiotów” (decyzja użytkownika z 2026-12-22, I-122). Wiersz otwiera ekran „Wszystkie zajęcia”, także w nieaktywnym semestrze:

- każdy kierunek z zajęciami ma zwijaną sekcję z kropką koloru, nazwą i liczbą przedmiotów; na początku sekcje są rozwinięte; kierunek ukryty na telefonie ma dopisek „ukryty na tym telefonie”, a kierunku bez zajęć nie ma na liście;
- przedmiot (`DOMAIN.md`, „Przedmiot”) ma jeden wiersz, a wiersze są w kolejności alfabetycznej; pod nazwą są jego zajęcia z typem, skrótem dnia i godzinami, na przykład „Laboratorium, pon. 08:00-09:30”, a przy rytmie A/B także „tydzień A” albo „tydzień B”; zajęcia jednorazowe mają datę zamiast dnia i są na końcu;
- części serii podzielonej „Od wybranej daty” z tym samym dniem i tymi samymi godzinami są jedną linią; część z innym dniem albo godzinami podaje swój okres, na przykład „do 4 paź” albo „od 5 paź”;
- dotknięcie wiersza otwiera „Terminy przedmiotu”, a powrót zachowuje zwinięte sekcje;
- semestr bez zajęć pokazuje „Ten semestr nie ma jeszcze zajęć.”.

Kolor kierunku wybiera się w kreatorze oraz przy dodawaniu i edycji kierunku w semestrze i w ustawieniach tym samym komponentem (decyzja użytkownika z 2026-09-28): dwa podglądy paska i nazwy kierunku, w motywie jasnym i ciemnym, dokładnie tak, jak pokaże je aplikacja; suwak „Odcień”, który zmienia tylko odcień, z torem czystych odcieni całego koła barw; suwak „Jasność”, który zmienia tylko jasność, z torem od czarnego przez czysty odcień do białego; pole „Kod koloru” (`#RRGGBB`), które przyjmuje każdy poprawny kod. Aplikacja zapisuje dokładnie wybrany kolor, a przy wyświetlaniu dopasowuje go do tła bieżącego motywu: pasek karty, kropki, znaczniki kalendarza i pasek widgetu do kontrastu co najmniej 3:1, a nazwę kierunku do 4,5:1. Gdy kolor wymaga dopasowania, pod podglądem pojawia się „W motywie jasnym kolor będzie ciemniejszy, aby był czytelny.” albo „W motywie ciemnym kolor będzie jaśniejszy, aby był czytelny.”. Kolory zapisane wcześniej zostają bez zmian, dopóki użytkownik ich nie zmieni.

Ekran „Kierunki” w ustawieniach pokazuje globalne kierunki: kropkę w kolorze kierunku, nazwę (powtórzone nazwy z numerem) i ikonę przejścia. Pod wstępem jest obrysowany przycisk z ikoną plusa „Dodaj kierunek”, widoczny także przy pustej liście, która pokazuje „Nie masz jeszcze kierunków.” (decyzja użytkownika z 2026-10-11, I-95). Przycisk otwiera ekran „Dodaj kierunek” z nazwą i kolorem; kolor na start ma odcień odległy od istniejących kierunków. Wstęp brzmi „Kierunek trafi do semestru {nazwa aktywnego semestru}. Nazwa i kolor są wspólne dla wszystkich semestrów.”, a bez aktywnego semestru „Kierunek pojawi się w planie po dodaniu go w ustawieniach semestru.”. Akcja „Dodaj kierunek” tworzy kierunek i od razu przypisuje go do aktywnego semestru ze wspólnym kalendarzem semestru (kalendarz o najniższym identyfikatorze), więc można dodać do niego zajęcia; komunikat „Dodano kierunek do semestru {nazwa}”. Bez aktywnego semestru albo gdy semestr nie ma kalendarza kierunek powstaje bez przypisania z komunikatem „Dodano kierunek”. Pusta nazwa jest odrzucana, a błąd zapisu zostawia formularz z wpisanymi danymi i pokazuje „Nie udało się dodać kierunku.”. Formularz nowego kierunku nie ma sekcji usuwania. Wiersz otwiera ekran „Edytuj kierunek” z nazwą, kolorem, „Zapisz kierunek” i „Anuluj”. Zmiana dotyczy wszystkich semestrów, planu i widgetu. Pusta nazwa jest odrzucana. Ekran „Edytuj kierunek” ma osobną akcję „Usuń kierunek” w kolorze błędu (decyzja użytkownika z 2026-10-08, I-73). Kierunek nieprzypisany do żadnego semestru usuwa się po potwierdzeniu w dialogu „Usunąć kierunek?”. Kierunek przypisany ma nieaktywną akcję i wyjaśnienie: „Kierunek jest używany w semestrach: {nazwy}. Aby go usunąć, najpierw usuń go z tych semestrów na ekranie Kierunki semestru.” Kaskadowego usuwania nie ma. Kropka koloru stoi też obok nazwy kierunku w wierszach ekranu „Kierunki” semestru i w opcjach pola „Istniejący kierunek”.

Każdy wiersz ekranu „Kierunki” w ustawieniach ma checkbox włączający i wyłączający kierunek (decyzja użytkownika z 2026-10-09, I-79). Wybór dotyczy kierunku we wszystkich semestrach i jest zapisany lokalnie na telefonie, jak aktywny semestr: nie trafia do eksportu ani synchronizacji. Wyłączony kierunek znika z „Dzisiaj”, „Planu” (także z opcji pola „Kierunek”), widgetu i powiadomień i nie jest liczony w kolizjach ani okienkach. Formularz zajęć, ekrany kierunków, semestry i eksport nadal widzą wszystkie kierunki. Zmiana od razu odświeża widget i przelicza alarmy powiadomień. Filtr „Kierunek” na „Planie” pozostaje osobnym, chwilowym wyborem tego jednego ekranu.

Szczegóły przyjęte przez użytkownika 2026-10-09 (makiety w artefakcie „MAK: dni wolne”, strona „Decyzje”):

- wiersz ma checkbox po lewej z obszarem dotyku 48 dp, a reszta wiersza (kropka koloru, nazwa, strzałka) dalej otwiera „Edytuj kierunek”; ukryty kierunek ma pod nazwą tekst „Ukryty na tym telefonie”; opis ekranu brzmi „Odznacz kierunek, aby ukryć jego zajęcia na tym telefonie. Nazwa i kolor są wspólne dla wszystkich semestrów.”;
- formularz zajęć pozwala wybrać ukryty kierunek; opcja ma dopisek „ukryty”, a po jej wyborze pod polem stoi „Ten kierunek jest ukryty na tym telefonie. Zajęcia zapiszą się, ale nie pojawią się w planie, dopóki go nie włączysz.”;
- gdy wszystkie kierunki aktywnego semestru są ukryte, „Dzisiaj” i „Plan” pokazują zamiast listy zajęć neutralny komunikat „Wszystkie kierunki są ukryte na tym telefonie.” z akcją „Kierunki” prowadzącą do ekranu „Kierunki”;
- gdy wszystkie kierunki aktywnego semestru są ukryte, widget pokazuje datę i tekst „Wszystkie kierunki są ukryte na tym telefonie.” (decyzja użytkownika z 2026-10-09); „Dzisiaj” nadal pokazuje tydzień semestru;
- gdy ukryta jest część kierunków aktywnego semestru, „Dzisiaj” pokazuje pod nazwą semestru wiersz z ikoną „Ukryty kierunek: {nazwa}” albo „Ukryte kierunki: {nazwy}”;
- przy pierwszym pobraniu planu z Dysku i przy ręcznym imporcie wybór ukrytych kierunków jest czyszczony, bo numery kierunków pochodzą wtedy z innego planu; przy kolejnych synchronizacjach zostają tylko numery kierunków, które nadal istnieją.

Ekran „Kierunki” semestru (decyzja użytkownika z 2026-09-28) pokazuje nagłówek „Przypisane kierunki”, pod nim obrysowany przycisk z ikoną plusa „Dodaj kierunek” i karty kierunków: kropka koloru, nazwa, kalendarz („wspólny” albo „osobny”) oraz akcje „Edytuj” i „Usuń”. „Dodaj kierunek” otwiera osobny ekran z formularzem: nowy albo istniejący kierunek, nazwa, kolor, wspólne albo osobne daty i tygodnie, akcje „Dodaj kierunek” i „Anuluj”. „Edytuj” otwiera ekran „Edytuj kierunek”, od góry: pole „Nazwa kierunku”; sekcja „Kalendarz w tym semestrze” (wybór kalendarza, gdy jest ich kilka, i „Rozdziel kalendarz” przy kalendarzu wspólnym; zmiana zapisuje się od razu po potwierdzeniu); paleta „Kolor kierunku”; informacja, że nazwa i kolor zmienią się we wszystkich semestrach; akcje „Zapisz kierunek” i „Anuluj”, które dotyczą nazwy i koloru.

Powiadomienia o okienkach (decyzja użytkownika z 2026-10-11, I-98, reguła w `DOMAIN.md`, sekcja „Okienka”) są domyślnie wyłączone, także po aktualizacji. „Dzień wcześniej” przychodzi o wybranej godzinie dnia poprzedniego z tytułem „Okienka jutro” i treścią „{liczba} {okienko|okienka|okienek}: 10:30-12:00, 14:00-15:30”. „Przed zajęciami” przychodzi z wybranym wyprzedzeniem przed zajęciami, po których zaczyna się okienko, z tytułem „Okienko po zajęciach” i treścią „Okienko 10:30-12:00 po zajęciach: {nazwa zajęć}”, w której nazwa zajęć stoi w mianowniku, bo aplikacja nie odmienia nazw. Powiadomienia o okienkach mają osobny kanał systemowy „Okienka w planie”, więc można je wyciszyć niezależnie od kanału „Kolizje w planie”. Dotknięcie powiadomienia otwiera „Plan” na dniu okienka, jak przy kolizjach. Powiadomienia mają na pasku stanu jednobarwną sylwetkę maku z przerwami między płatkami (`ic_notification`), w rozwiniętym powiadomieniu w kolorze płatków maku (decyzja użytkownika z 2026-10-20).

Na Androidzie 13 i nowszym włączenie powiadomień przy braku zgody prosi o zgodę systemową. Na Androidzie 12 taka zgoda nie istnieje, więc aplikacja otwiera systemowe ustawienia powiadomień aplikacji, a po powrocie odświeża stan „Zablokowane przez system”.

Ekran „Powiadomienia” ma układ zwartej listy według tematu (decyzja użytkownika z 2026-10-11, wariant C z artefaktu „MAK: semestr i powiadomienia”, I-97). Od góry: komunikat „Zablokowane przez system”, gdy dotyczy; karta bez nagłówka z przełącznikiem „Wszystkie powiadomienia”; nagłówek „Kolizje” i karta z wierszami rodzajów „Dzień wcześniej” i „Przed zajęciami” oddzielonymi separatorem; nagłówek „Okienka” i karta z takimi samymi wierszami dla powiadomień o okienkach (I-98), z własną godziną i wyprzedzeniem; pod sekcjami tekst o opóźnieniu Androida. Wiersz rodzaju ma pogrubiony tytuł, pod nim wartość w kolorze akcentu z małą ikoną rozwinięcia („O 20:00” albo „30 min wcześniej”) i przełącznik po prawej. Wartość i przełącznik są osobnymi celami dotyku; wartość ma co najmniej 48 dp wysokości, opis dla czytnika „{sekcja} {wiersz}, {wartość}, zmień” i jest aktywna także przy wyłączonym rodzaju, aby można było ustawić ją przed włączeniem. Dotknięcie wartości otwiera dialog z tytułem „{sekcja}: {wiersz}” (np. „Kolizje: przed zajęciami”), listą opcji jednokrotnego wyboru i akcjami „Anuluj” oraz „Zapisz”; „Anuluj” niczego nie zmienia, a otwarty dialog przetrwa obrót ekranu. Odrzucone: pola wyboru pod każdym rodzajem (wariant A) i grupowanie według pory ze wspólną godziną i wyprzedzeniem (wariant B). Ekran zawsze pokazuje wszystkie rodzaje powiadomień (decyzja użytkownika z 2026-10-11, I-97). Główny przełącznik włącza albo wyłącza wszystkie rodzaje naraz; jest włączony, gdy włączony jest co najmniej jeden rodzaj, i wyłączony, gdy żaden. Włączenie jednego rodzaju włącza główny przełącznik, a wyłączenie ostatniego go wyłącza. Włączenie dowolnego przełącznika, gdy system blokuje powiadomienia, prosi o zgodę systemu. Pod sekcjami tekst pomocniczy informuje, że Android może opóźnić powiadomienie o kilkanaście minut. Zapisane ustawienia ze starszych wersji z wyłączoną funkcją czytają się jako wszystkie rodzaje wyłączone.

Ekrany podrzędne ustawień rozdzielają komunikaty, pola, wiersze i przyciski odstępem co najmniej 12 dp. Komunikat informacyjny ma 16 dp paddingu poziomego, 12 dp pionowego i tekst co najmniej 12 sp.

Ekran „Dane” zawiera eksport, import oraz opis skutków pełnego zastąpienia danych. Globalny próg długości okienka z opcjami 20, 30, 45 i 60 min, domyślnie 30 minut, umieścić w ustawieniach planu. Pod nim stoi pole wyboru „Minimalna przerwa” z opcjami 0, 5, 10, 15 i 20 min, domyślnie 0 min, i opisem „Zajęcia z krótszą lub równą przerwą są kolizją.” (decyzja użytkownika z 2026-10-09, I-80, reguła w `DOMAIN.md`, sekcja „Kolizje”). Najmniejszy próg okienka nie jest mniejszy od największej minimalnej przerwy, więc żadna przerwa nie jest jednocześnie kolizją i okienkiem; zapisany wcześniej próg 15 min aplikacja odczytuje jako 20 min (decyzja użytkownika z 2026-10-09). Oba ustawienia zostają na ekranie głównym ustawień, bez osobnego ekranu. Jeśli przybędzie więcej ustawień planu niezwiązanych z semestrem, wydzielić dla nich osobny ekran zamiast rozbudowywać ekran główny.

Ekran „O aplikacji” zaczyna się nagłówkiem z logo, nazwą „Mój Akademicki Kalendarz”, wierszem „Autor: r3tza”, wierszem z zainstalowaną wersją i krótkim opisem celu aplikacji zgodnym z `README.md`. Dopóki wersja zaczyna się od 0, nagłówek zawiera komunikat „Wersja przed pełnym wydaniem” z uprzedzeniem o możliwych błędach i zachętą do kopii zapasowej. Pod nim są sekcje „Możliwości” (lista funkcji z `README.md`, punktory w kolorze neutralnym), „Dane i prywatność” (dane na telefonie; przy włączonej kopii Google i blokadzie ekranu Android dołącza plan i ustawienia do zaszyfrowanej kopii i przywraca je po ponownej instalacji, I-14; podstawowe funkcje działają bez konta i sieci; sieć służy aktualizacjom z GitHuba, a plan trafia do sieci tylko po włączeniu synchronizacji Google) oraz „Ostatnie zmiany”. Hierarchię budują nagłówki sekcji i odstępy; tylko lista „Ostatnie zmiany” stoi na karcie (I-55). „Ostatnie zmiany” pokazują najwyżej trzy znane wydania od najnowszego, rozdzielone separatorem: nagłówek „Wersja {wersja}”, datę w formie „19 września 2026”, ikonę i słowo „Zainstalowana” przy bieżącej wersji i zmiany jako listę punktowaną. Historia pochodzi z notatek wydań w APK (`STACK.md`, sekcja „Wydania i licencja”); wydanie bez zmian odczuwalnych dla użytkownika pokazuje „Pomniejsze poprawki”. Wersja zainstalowana, której nie ma w historii, nie tworzy pustej pozycji. Przy dopasowaniu wersji aplikacja pomija przyrostek `-debug`. Ekran nie zawiera akcji aktualizacji.

Ekran „Aktualizacja” otwierają wiersz „Aktualizacja do {wersja}” w ustawieniach i akcja „Zobacz” na banerze „Dzisiaj”. Pokazuje dostępną wersję i jej notatki jako listę punktowaną, po jednej zmianie w linii („Brak informacji”, gdy wydanie nie ma notatek), akcję „Pobierz aktualizację”, postęp z akcją „Anuluj”, prośbę o zgodę systemową, akcję „Zainstaluj” i wynik instalacji. Błędy braku miejsca, przerwanego pobierania, uszkodzonego pliku, obcego pakietu, starszej wersji i innego podpisu mają krótkie komunikaty. Po braku miejsca, przerwanym pobieraniu, uszkodzonym pliku albo nieudanej instalacji ekran oferuje „Pobierz ponownie”. Po obcym pakiecie, starszej wersji i innym podpisie ponowienie jest niedostępne. Jeśli ekran otwarto bez informacji o wersji, pokazuje „Brak informacji o nowej wersji.” i akcję „Sprawdź teraz”.

Po anulowaniu systemowej instalacji ekran pokazuje „Instalacja została anulowana.”. Przez trzy minuty akcja „Ponów instalację” sprawdza zachowany APK i przekazuje go instalatorowi bez połączenia z siecią (I-113). Po upływie limitu albo utracie pliku ekran oferuje „Pobierz ponownie”. Kolejne anulowanie rozpoczyna nowy limit. Wyjście z ekranu zachowuje możliwość ponowienia, dopóki działa jego ViewModel. Po zamknięciu procesu trzeba pobrać APK ponownie.

W trakcie pobierania ekran pokazuje pobraną ilość danych i całkowity rozmiar APK, jeśli jest znany. Dobiera jednostki do wartości, na przykład „Pobrano 2 MB z 24 MB”.

Automatyczne sprawdzanie jest domyślnie wyłączone. Przy wyłączonym przełączniku opis brzmi „Nowe wersje nie pojawią się same.”, a przy włączonym „Sprawdzanie raz dziennie.”; informacja o połączeniu z GitHubem należy do polityki prywatności (decyzja użytkownika z 2026-10-08, I-74). Po włączeniu aplikacja sprawdza wersję przy uruchomieniu najwyżej raz na 24 godziny, bez pracy w tle i bez komunikatu o braku sieci. Dostępna wersja pokazuje na „Dzisiaj” neutralny baner z przyciskami tekstowymi „Nie teraz” i „Zobacz” wewnątrz banera, wyrównanymi do prawej; pominięta wersja pozostaje ukryta, a wyższy `versionCode` pokazuje się ponownie.

Po automatycznym sprawdzeniu aplikacja może pokazać powiadomienie „Dostępna aktualizacja MAK” raz na kompatybilną wersję (I-116). Kanał „Aktualizacje aplikacji” działa za zgodą Androida i można go wyciszyć w ustawieniach systemowych. Dotknięcie powiadomienia otwiera ekran „Aktualizacja”. Jeśli aplikacja musi ponownie pobrać informacje o wydaniu, pokazuje wynik sprawdzenia na tym ekranie. „Nie teraz” ukrywa baner na „Dzisiaj”. Powiadomienie ma własny zapis wyświetlonych wersji.

Ekrany podrzędne mają własne trasy w jednym `NavHost`, przewidywalny systemowy powrót i tytuł w topbarze. Stan ekranu głównego po powrocie nie może się resetować ani automatycznie otwierać innej sekcji.

Eksport i import używają lokalnego pliku JSON z polem `schemaVersion`. Plan bez ograniczonych okresów zajęć jest zapisywany w wersji 4, a plan z podzieloną serią w wersji 5 (I-114). Import przyjmuje wersje od 2 do 5. Format od wersji 4 zawiera dni wolne (I-81). W wersji 2 notatki do przeniesionych terminów są przepinane na datę oryginalną zgodnie z regułą migracji bazy. Plik z wyższą wersją wywołuje komunikat „Plik pochodzi z nowszej wersji MAK. Zaktualizuj aplikację.” (I-83).

Użytkownik wybiera plik przez systemowy wybór dokumentu. Format zawiera globalne kierunki, semestry, przypisania, kalendarze akademickie, zajęcia z tekstem prowadzącego, korekty, notatki i zmiany wystąpień, a od I-81 także dni wolne.

Import powinien:

- sprawdzić poprawność struktury pliku, w tym kolor kierunku w formacie `#RRGGBB` (I-103);
- pokazać podsumowanie danych przed zapisaniem, także liczbę zakresów dni wolnych w wierszu „Dni wolne” (I-103);
- ostrzec, że operacja zastąpi wszystkie lokalne dane;
- po potwierdzeniu wykonać pełne zastąpienie w jednej transakcji;
- przy błędzie pozostawić dotychczasową bazę bez zmian.

## Odbiór na urządzeniu

Odbiór na urządzeniu jest odrębnym kryterium od kompilacji testów Android. Lista zawiera tylko otwarte scenariusze; zamknięte są w archiwum `QUEUE.md`.

- Sprawdzić zgodę na powiadomienia, alarm wieczorny i przed zajęciami, restart, zmianę czasu, anulowanie kolizji i kliknięcie powiadomienia (O-04).
- Sprawdzić tablet (O-08) w pionie, w poziomie i w podzielonym ekranie: boczny pasek nawigacji od 600 dp, dolny pasek poniżej, treść nie szersza niż 640 dp, „Dzisiaj” w dwóch kolumnach od 840 dp, wybór daty i godziny w całości i po polsku (w oknie niższym niż 560 dp wybór godziny ma układ poziomy, a wybór daty otwiera się w trybie wpisywania, I-44), wybór zakresu dni wolnych w oknie niższym niż 560 dp pokazuje cały miesiąc po przewinięciu, zachowanie bieżącego ekranu i wpisanych danych po obrocie.
- Scenariusze I-95 do I-98 zapisane w ich wierszach w `QUEUE.md`.
