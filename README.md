# Nowenna pompejańska

Prosta, w pełni offline aplikacja na Androida, która pomaga odmówić 54-dniową
Nowennę pompejańską. Interfejs i wszystkie teksty modlitw są po polsku.

Wygląd aplikacji jest celowo minimalistyczny, z myślą o czytnikach e-ink:
czarny tekst, obramowania i ikony na białym tle, bez szarości, cieni,
animacji i efektów dotyku.

Aplikacja powstała jako wotum wdzięczności Bogu za wszystkie łaski dane za przyczyną
Najświętszej Maryi Panny po wielu wspólnych walkach i rozważaniu tajemnic z ziemskiego
życia Pana Jezusa podczas wielu nowenn pompejańskich.
Aplikacja powstała przy użyciu darmowych modeli LLM.

## Zrzuty ekranu

| Start | Strona główna | Tekst modlitwy |
| --- | --- | --- |
| ![Ekran startowy](screenshots/01-start.png) | ![Strona główna](screenshots/02-strona-glowna.png) | ![Tekst modlitwy](screenshots/03-modlitwa.png) |

| Kalendarz | Ustawienia | Dzień ukończony | Zakończenie |
| --- | --- | --- | --- |
| ![Kalendarz](screenshots/04-kalendarz.png) | ![Ustawienia](screenshots/05-ustawienia.png) | ![Dzień ukończony](screenshots/06-dzien-ukonczony.png) | ![Zakończenie nowenny](screenshots/07-zakonczono.png) |

## Jak działa aplikacja

- **Ekran startowy** — przycisk `Start` rozpoczyna nowennę od dzisiaj jako
  dnia 1. Przycisk `Wybierz dzień` otwiera kalendarz, w którym można wybrać
  datę rozpoczęcia z ostatnich 54 dni (włącznie z dzisiaj). Jeśli wybrany
  zostanie dzień z przeszłości, wszystkie wcześniejsze dni zostaną oznaczone
  jako odmówione, a bieżący dzień nowenny zostanie wyliczony automatycznie.
- **Pięć stron modlitwy** — `Początek`, `Tajemnice radosne`,
  `Tajemnice bolesne`, `Tajemnice chwalebne`, `Zakończenie`. Strony można
  przełączać strzałkami; nawigacja zapętla się.
- **Lista modlitw** — każdy wiersz ma ikonę książki (tekst modlitwy lub
  fragmentu Pisma Świętego), a na stronach z tajemnicami także ikonę rąk
  (stały zestaw modlitw dziesiątka). Po prawej stronie jest duży checkbox.
  Przycisk `Zaznacz wszystko.` zaznacza całą stronę i przechodzi do następnej.
- **Okno z tekstem** — otwiera się na pełnym ekranie, z białym tłem i czarnym
  tekstem. Zamknięcie: przycisk `X`. Przewijanie: dotknięcie lewej części
  ekranu pokazuje poprzednią stronę tekstu, a prawej — następną. Tekst jest
  automatycznie dopasowywany do rozmiaru ekranu; jeśli się nie mieści, jest
  dzielony na strony.
- **Ukończenie dnia** — po zaznaczeniu wszystkich 23 pozycji danego dnia
  pojawia się komunikat `Dziś już odmówiono wszystkie modlitwy.` oraz przycisk
  `RESET DZISIEJSZYCH POSTĘPÓW`. Reset czyści tylko dzisiejsze zaznaczenia i
  wraca do strony `Początek`.
- **Północ / nowy dzień** — po zmianie daty aplikacja pokazuje nowy dzień z
  pustymi checkboxami i wraca do strony `Początek`.
- **Brakujące dni** — jeśli aplikacja zostanie otwarta po jednym lub kilku
  dniach bez kompletnego odmówienia modlitw, pojawia się okno z informacją
  o zaległości i dwoma działaniami: `przerwij nowennę i zacznij od nowa` albo
  `zaznacz wszystkie i kontynuuj`.
- **Kalendarz** — pokazuje 54 dni nowenny w formie siatki. Dni odmówione,
  które już minęły, mają grubszą ramkę i pogrubiony numer. Dzień bieżący jest
  oznaczony znacznikiem w rogu.
- **Ustawienia** — przyciski `A−`, `Auto`, `A+` zmieniają rozmiar tekstu.
  Podgląd pokazuje efekt od razu. Ustawienie jest zapamiętywane także po
  rozpoczęciu nowenny od nowa.
- **Zakończenie nowenny** — po ukończeniu dnia 54 aplikacja pokazuje komunikat
  o zakończeniu nowenny i przycisk `zacznij nową nowennę`.

W dniach 1–27 na stronie `Zakończenie` wyświetlana jest `Modlitwa błagalna`,
a w dniach 28–54 `Modlitwa dziękczynna`.

## Wymagania

- Android 10 lub nowszy (`minSdk 29`)
- Brak wymaganych uprawnień
- Brak dostępu do internetu, brak analityki, brak reklam

Wszystkie dane (postęp, data rozpoczęcia, ustawienie rozmiaru tekstu) są
zapisywane lokalnie na urządzeniu.

## Instalacja APK

1. Pobierz plik [`nowenna-pompejanska.apk`](nowenna-pompejanska.apk) na telefon.
2. Otwórz go w menedżerze plików.
3. Jeśli Android zapyta o instalację z nieznanego źródła, zezwól na instalację
   tylko dla używanej aplikacji (np. menedżera plików lub przeglądarki).
4. Zainstaluj aplikację i uruchom `Rosary`.

Instalacja przez ADB:

```bash
adb install -r nowenna-pompejanska.apk
```

## Budowanie ze źródeł

Źródła znajdują się w katalogu [`sources/`](sources/).

Potrzebne narzędzia:

- JDK 21 (kompilacja do bytecode Java 17)
- Android SDK z platformą i narzędziami budowania `35`
- Gradle Wrapper jest dołączony do projektu (Gradle 8.10.2)

Przykład budowania:

```bash
cd sources
export JAVA_HOME=/ścieżka/do/jdk-21
export ANDROID_HOME=/ścieżka/do/Android/Sdk

./gradlew assembleDebug
```

Wynikowy APK:

```text
sources/app/build/outputs/apk/debug/app-debug.apk
```

Jeśli używasz Android Studio lub lokalnego środowiska z `local.properties`,
możesz ustawić ścieżkę do SDK w pliku `sources/local.properties`:

```properties
sdk.dir=/ścieżka/do/Android/Sdk
```

Ten plik nie jest dołączony do repozytorium, bo jest zależny od lokalnego
środowiska.

## Testy

```bash
cd sources
export JAVA_HOME=/ścieżka/do/jdk-21
export ANDROID_HOME=/ścieżka/do/Android/Sdk

./gradlew testDebugUnitTest lintDebug
```

## Prywatność

Aplikacja działa w całości lokalnie. Nie ma uprawnień sieciowych, nie wysyła
danych i nie korzysta z usług zewnętrznych.

## Licencja

Projekt jest udostępniony na licencji GNU General Public License v3.0.
Zobacz plik [`LICENSE`](LICENSE).
