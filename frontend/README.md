# EduEvent — frontend

Interfejs React + Vite obsługuje konta, sesje i role w Module 1 oraz panel wydarzeń w Module 2. Żądania do obu modułów korzystają ze wspólnej sesji. [API i integracja](../README.md#api-i-integracja)

## Wymagania

- Node.js 20 lub nowszy (zweryfikowano na Node 26 / npm 11).
- Uruchomiony backend EduEvent. [Szybki start](../README.md#uruchomienie-lokalne)

## Uruchomienie

```bash
cd frontend
npm ci
npm run dev
```

Aplikacja działa pod `http://localhost:5173`. Serwer Vite przekazuje żądania `/api` do backendu. Domyślny adres backendu to `http://localhost:8080`. Inny ustawisz zmienną `BACKEND_URL`.

```bash
BACKEND_URL=http://localhost:8081 npm run dev
```

PowerShell: `$env:BACKEND_URL = 'http://localhost:8081'; npm run dev`.

| Polecenie | Przeznaczenie |
|---|---|
| `npm run dev` | Serwer deweloperski z proxy `/api` |
| `npm run build` | Build produkcyjny do `dist/` |
| `npm run preview` | Podgląd buildu z tym samym proxy |
| `npm test` | Testy reguł walidacji i klienta API wydarzeń (`node --test`) |

Build z `dist/` serwuj pod tym samym origin co `/api`, np. przez reverse proxy.

## Widoki

| Adres | Dostęp | Zawartość |
|---|---|---|
| `#/register` | Gość | Rejestracja konta uczestnika |
| `#/login` | Gość | Logowanie |
| `#/profile` | Zalogowany | Profil, edycja danych, zmiana loginu i hasła |
| `#/admin` | Rola `ADMIN` | Lista kont, filtrowanie, zmiana ról |
| `#/events` | Rola `ORGANIZER` lub `ADMIN` | Lista własnych wydarzeń, tworzenie, edycja, publikacja, archiwizacja i usuwanie |
| `#/catalog` | Każda rola | Katalog opublikowanych wydarzeń, szczegóły, wyszukiwanie, filtrowanie i sortowanie |
| `#/attendance` | Zalogowany użytkownik; organizator lub administrator zarządza wydarzeniami, których jest właścicielem | Historia obecności, lista uczestników, ręczna zmiana statusu i statystyki frekwencji |
| `#/calendar` | Każda rola | Kalendarz wydarzeń (widok dzienny, tygodniowy i miesięczny), filtr „Tylko moje zapisane”, oznaczenia ról i konfliktów oraz szczegóły wydarzenia |
| `#/schedule` | Zalogowany (`PARTICIPANT`, `ORGANIZER`, `ADMIN`) | Chronologiczny harmonogram w wybranym zakresie dat (`dataOd`–`dataDo`), statystyki oraz alerty konfliktów terminu i miejsca |
Ukrywanie widoków służy wyłącznie interfejsowi — o dostępie decyduje backend.

## Sesja

- `sessionId` i `expiresAt` są przechowywane w `sessionStorage` (uzgodniona decyzja): odświeżenie karty nie wylogowuje, każda karta ma osobną sesję, nic nie trafia do `localStorage`.
- Po starcie aplikacja pokazuje stan sprawdzania i odtwarza użytkownika dopiero po `200` z `GET /users/me`. Błąd sieci daje ekran z ponowieniem.
- `401` z operacji chronionej kończy sesję lokalnie i wraca do logowania z komunikatem. `403` odświeża profil i widoki, sesja zostaje.
- Po czasie `expiresAt`, przy powrocie do karty i przed wejściem do panelu administratora aplikacja ponownie pyta serwer o profil i rolę.
- Zmiana hasła: `401` jest weryfikowane przez `GET /users/me` (złe stare hasło vs. nieważna sesja); po `204` aplikacja czyści sesję i prosi o logowanie nowym hasłem.
- Wylogowanie bez potwierdzenia serwera (błąd sieci) zostawia sesję i pokazuje przycisk ponowienia.

## Struktura

```text
src/
├── api/          klienci REST kont i wydarzeń oraz reguły walidacji kont
├── auth/         AuthProvider (stan sesji) i routing na hashu
├── components/   pola formularza, okno modalne, znacznik roli
├── pages/        rejestracja, logowanie, profil, panel administratora i panel wydarzeń
├── styles.css    niezmieniona kopia IO-main/frontend/src/styles.css
└── accounts.css  klasy dodane dla widoków Modułu 1
```

## Pierwszy administrator

Zarejestruj konto operatora i potwierdź jego tożsamość. Operator bazy może nadać rolę pierwszemu kontu `ADMIN` przez [skrypt SQL](../scripts/grant-first-admin.sql). Skrypt wymaga UUID, loginu i e-maila aktywnego konta `PARTICIPANT` oraz braku administratora w bazie. Z katalogu głównego repozytorium uruchom poniższe polecenie dla domyślnej bazy Compose. Zastąp wartości `UUID_KONTA`, `LOGIN_KONTA` i `EMAIL_KONTA` danymi konta. Jeśli zmieniono `POSTGRES_USER` lub `POSTGRES_DB`, podaj własne wartości po `-U` i `-d`.

```bash
docker compose cp scripts/grant-first-admin.sql postgres:/tmp/grant-first-admin.sql
docker compose exec -T postgres psql -X -U eduevent -d eduevent -v "account_id=UUID_KONTA" -v "account_login=LOGIN_KONTA" -v "account_email=EMAIL_KONTA" -f /tmp/grant-first-admin.sql
```
