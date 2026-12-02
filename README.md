# Segrego – harmonogram wywozu odpadów (Ostrołęka)

Aplikacja na Androida (8.0+), która:

- **sama pobiera harmonogramy** ze strony Urzędu Miasta Ostrołęki (artykuł „Harmonogramy odbioru odpadów na rok …” i jego trzy PDF-y), czyta tabele i zapisuje terminy z podziałem na frakcje,
- **pokazuje własny kalendarz**: widok miesiąca z kolorowymi kropkami frakcji, przewijanie w przód i wstecz, lista wszystkich nadchodzących terminów, filtrowanie po frakcjach,
- **wysyła przypomnienia na ekranie blokady** – liczbę dni przed odbiorem (0–14) i godzinę ustawiasz sam, opcjonalnie dodatkowe przypomnienie rano w dniu odbioru,
- **obsługuje wiele adresów** (dom, rodzice, firma) – każdy z własnym harmonogramem, frakcjami i przełącznikiem powiadomień,
- co 12 godzin sprawdza stronę miasta, **wykrywa zmiany w harmonogramie i nowy rok** (od października szuka już harmonogramu na kolejny rok) i powiadamia o nich.

## Jak Ostrołęka publikuje terminy (ważne)

Miasto **nie dzieli się na rejony** – jest jeden harmonogram dla całej Ostrołęki, osobny dla:
zabudowy jednorodzinnej, wielorodzinnej i nieruchomości niezamieszkałych (te ostatnie z wariantem 2× lub 4× w miesiącu).
Dlatego aplikacja przy dodawaniu adresu:

1. wyszukuje adres w OpenStreetMap i sprawdza, czy to Ostrołęka,
2. jeśli mapa zna typ budynku, **podpowiada rodzaj zabudowy** (oznaczenie „z mapy”),
3. przypisuje adresowi właściwy harmonogram.

Frakcje: zmieszane, popiół (domyślnie wyłączony – odbiór tylko po zgłoszeniu w UM), tworzywa i metale, papier, szkło, bio kuchenne, bio zielone, choinki.

## Budowanie przez GitHub Actions

1. Utwórz repozytorium na GitHubie i wrzuć do niego zawartość tego folderu (z ukrytymi plikami `.github` i `.gitignore`).
2. Wejdź w **Actions** – workflow **Build Segrego APK** uruchomi się sam po pushu (albo ręcznie przyciskiem *Run workflow*).
3. Po ok. 5–8 minutach pobierz artefakt **Segrego-APK** (plik `Segrego-1.0.N.apk`) i zainstaluj go na telefonie.
4. Tag `v1.0` (np. `git tag v1.0 && git push --tags`) dodatkowo tworzy wydanie (Release) z APK.

Workflow po kolei:
- uruchamia testy jednostkowe parsera i planowania przypomnień,
- **pobiera prawdziwe PDF-y z ostroleka.pl i sprawdza na nich parser** (artefakt `live-parser-output` zawiera odczytane tabele i porównanie z danymi wbudowanymi; ten krok nie blokuje budowania),
- buduje podpisany APK.

### Podpis APK

Domyślnie APK jest podpisany stałym kluczem z `app/debug.keystore`, więc kolejne wersje instalują się „na” poprzednie bez odinstalowywania.
Jeśli chcesz własny klucz, dodaj w *Settings → Secrets and variables → Actions* sekrety:

| Sekret | Zawartość |
|---|---|
| `SIGNING_KEYSTORE_BASE64` | `base64 -w0 moj-klucz.jks` |
| `SIGNING_STORE_PASSWORD` | hasło keystore |
| `SIGNING_KEY_ALIAS` | alias klucza |
| `SIGNING_KEY_PASSWORD` | hasło klucza |

(Zmiana klucza oznacza jednorazową reinstalację aplikacji.)

## Pierwsze uruchomienie na telefonie

1. Ekran powitalny → **Twój adres** (wyszukaj, np. „Kopernika 5”) → rodzaj zabudowy → **Przypomnienia**.
2. Zezwól na powiadomienia.
3. W **Ustawieniach → Uprawnienia** włącz „Dokładne alarmy” (Android 12+), żeby przypomnienia przychodziły co do minuty. Na telefonach Xiaomi, Huawei, Oppo i Samsung warto też wyłączyć oszczędzanie baterii dla aplikacji.
4. Pełna treść na ekranie blokady wymaga w systemie opcji „Pokazuj całą treść powiadomień”.

## Architektura

```
core/        czysty Kotlin (testowany): model, parser tabel PDF, planowanie przypomnień
source/      OstrolekaSource (scraping strony + PDF), PdfGlyphExtractor (PdfBox-Android), AddressSearch (Nominatim)
data/        Repo – profile, ustawienia, harmonogramy (SharedPreferences + pliki)
work/        ScheduleSync + SyncWorker (WorkManager, co 12 h)
notify/      AlarmManager → ReminderReceiver → powiadomienie (kanał HIGH, VISIBILITY_PUBLIC)
ui/          Jetpack Compose + Material 3: Start, Kalendarz, Adresy, Ustawienia, onboarding
assets/bundled/  harmonogramy 2026 jako kopia zapasowa (gdy brak internetu przy pierwszym starcie)
```

**Parser** nie polega na kolejności tekstu w PDF. Odczytuje położenie każdego znaku, wyznacza wiersze po nazwach miesięcy,
a kolumny po słowach nagłówka (ZMIESZANE, POPIÓŁ, TWORZYWA, PAPIER, SZKŁO, kuchenne, roślin). Dzięki temu poradzi sobie,
gdy miasto przestawi kolumny lub zmieni szerokość tabeli. Gdy nagłówka nie da się odczytać, używa kolejności z 2026 r.
Jeżeli PDF jest nieczytelny (np. skan), aplikacja zostaje przy ostatnim poprawnym harmonogramie i pokazuje błąd w Ustawieniach.

Testy lokalne: `./gradlew testDebugUnitTest`; test na żywych PDF-ach: `./gradlew testDebugUnitTest --tests '*LivePdfTest*' -Plive`.

## Zastrzeżenie

Aplikacja nieoficjalna. W razie rozbieżności obowiązuje harmonogram Urzędu Miasta Ostrołęki.
Kontakt z odbiorcą odpadów: Ostrołęckie Przedsiębiorstwo Komunalne, tel. 29 69 11 472.
