# EduEvent — konta i wydarzenia

Moduły 1, 2, 3, 4, 6 i 7 działają w jednej aplikacji Spring Boot, korzystają ze wspólnej bazy PostgreSQL i mają wspólny interfejs React.


| Moduł | Funkcje | Kod backendu |
|---|---|---|
| 1 — Użytkownicy i autoryzacja | Rejestracja, logowanie, wylogowanie, profil, zmiana loginu i hasła oraz zarządzanie rolami | [`pl.eduevent.users`](src/main/java/pl/eduevent/users/) |
| 2 — Zarządzanie wydarzeniami | Kategorie, tworzenie i edycja wydarzeń, publikacja, archiwizacja oraz usuwanie | [`pl.eduevent.event`](src/main/java/pl/eduevent/event/) |
| 3 — Katalog i wyszukiwanie wydarzeń | Publiczna lista i szczegóły opublikowanych wydarzeń, wyszukiwanie po tytule i opisie, filtrowanie, sortowanie oraz prezentacja wolnych miejsc | [`pl.eduevent.catalog`](src/main/java/pl/eduevent/catalog/) |
| 4 — Zapisy uczestników | Rejestracja na wydarzenia, anulowanie, lista rezerwowa i automatyczne przesuwanie z listy rezerwowej do głównej | [`pl.eduevent.eventRegistration`](src/main/java/pl/eduevent/eventRegistration/)|
| 5 — Kalendarz i harmonogram | Widok kalendarza (dzienny, tygodniowy, miesięczny), indywidualny harmonogram użytkownika, filtrowanie własnych wydarzeń oraz wykrywanie konfliktów terminu i miejsca | [`pl.eduevent.calendar`](src/main/java/pl/eduevent/calendar/) |
| 6 — Obecność i frekwencja | Lista obecności, ręczne oznaczanie, potwierdzanie obecności kodem QR, podsumowanie i historia uczestnika | [`pl.eduevent.attendance`](src/main/java/pl/eduevent/attendance/) |
| 7 — Powiadomienia | Powiadomienia in-app o zapisie, awansie z listy rezerwowej, zmianie terminu, odwołaniu i przypomnieniu, historia ze statusem przeczytania oraz wysyłka e-mail | [`pl.eduevent.notification`](src/main/java/pl/eduevent/notification/) |

Moduł 1 wydaje identyfikator sesji i przy każdym żądaniu uwierzytelnionym weryfikuje sesję oraz bieżącą rolę. Moduł 2 korzysta z tej samej tożsamości i sprawdza uprawnienia do konkretnego wydarzenia. Wyłączenie konta unieważnia jego sesje. Po ponownej aktywacji użytkownik loguje się od nowa.

## Technologie

- Backend — Java 25, Spring Boot 4.2, Spring Security, Spring Data JPA i Hibernate. Maven Wrapper jest dołączony do repozytorium.
- Baza — PostgreSQL 19 w konfiguracji Docker Compose i migracje Flyway.
- Frontend — React 19 i Vite 6.
- Testy — JUnit Jupiter, Mockito, Testcontainers i `node --test`.

<a id="uruchomienie-lokalne"></a>

## Szybki start

Do uruchomienia całości lokalnie potrzebujesz Dockera z Compose oraz Node.js z npm. JDK 25 jest potrzebne, jeśli uruchamiasz backend lub jego testy na hoście.

1. Skopiuj [`.env.example`](.env.example) do `.env` poleceniem `cp .env.example .env` lub `Copy-Item .env.example .env` w PowerShell. Ustaw `POSTGRES_PASSWORD` w skopiowanym pliku.
2. Uruchom PostgreSQL i backend obu modułów z katalogu głównego repozytorium.

   ```bash
   docker compose --profile app up -d --build
   ```

3. Uruchom frontend w osobnym terminalu.

   ```bash
   cd frontend
   npm ci
   npm run dev
   ```

Frontend działa domyślnie pod `http://localhost:5173`, backend pod `http://localhost:8080`, a PostgreSQL na porcie `55432`. Vite przekazuje żądania `/api` do backendu. Jeśli zmienisz adres lub port backendu, ustaw `BACKEND_URL` w powłoce przed uruchomieniem Vite.

### Backend uruchamiany na hoście

Uruchom samą bazę przez `docker compose up -d postgres` albo użyj istniejącego PostgreSQL. Ustaw w powłoce `DB_URL`, `DB_USERNAME` i `DB_PASSWORD`. Dla domyślnej bazy z Compose adres JDBC to `jdbc:postgresql://127.0.0.1:55432/eduevent`, użytkownik to `eduevent`, a hasło pochodzi z `.env`. Compose czyta `.env` automatycznie. Proces Maven potrzebuje zmiennych w swojej powłoce.

| Środowisko | Polecenie |
|---|---|
| Windows / PowerShell | `.\mvnw.cmd spring-boot:run` |
| Linux / macOS | `./mvnw spring-boot:run` |

Opcjonalna zmienna `SESSION_TTL` ustala czas ważności nowej sesji. Domyślna wartość to `PT24H`.

### Dostęp do paneli

| Widok | Dostęp i przeznaczenie |
|---|---|
| `#/` | Publiczny katalog opublikowanych wydarzeń z wyszukiwaniem, filtrami i szczegółami |
| `#/register` i `#/login` | Rejestracja konta uczestnika i logowanie |
| `#/profile` | Odczyt i edycja profilu zalogowanego użytkownika |
| `#/admin` | Lista kont i zmiana ról przez `ADMIN`. Dodatkowe operacje kont są dostępne przez API. |
| `#/catalog` | Katalog opublikowanych wydarzeń dla każdej roli |
| `#/events` | Zarządzanie własnymi wydarzeniami przez `ORGANIZER` lub `ADMIN`. Dla `PARTICIPANT` otwiera katalog. |
| `#/attendance` | Własna historia dla zalogowanego użytkownika; organizator lub administrator zarządza frekwencją wydarzeń, których jest właścicielem. Zeskanowanie kodu QR otwiera stronę aplikacji, która automatycznie potwierdza obecność. |
| `#/notifications` | Powiadomienia zalogowanego użytkownika: historia, filtr nieprzeczytanych i oznaczanie jako przeczytane. Licznik nieprzeczytanych jest widoczny na zakładce. |
| `#/calendar` | Kalendarz wydarzeń (widok dzienny, tygodniowy i miesięczny) dostępny dla każdej roli; zalogowany użytkownik widzi swoje zapisy, wydarzenia organizowane oraz oznaczenia konfliktów i może filtrować tylko własne wydarzenia |
| `#/schedule` | Indywidualny harmonogram zalogowanego użytkownika w wybranym zakresie dat (`dataOd`–`dataDo`) z podsumowaniem statystyk oraz wykrywaniem konfliktów terminu i miejsca |

Pierwszą rolę `ADMIN` nadaje operator bazy. Administrator może następnie nadać rolę `ORGANIZER` z panelu kont. [Instrukcja nadania pierwszej roli ADMIN](frontend/README.md#pierwszy-administrator)

## API i integracja

Operacje chronione w modułach używają nagłówka `Authorization: Bearer <sessionId>`.

| Moduł | REST API | Kontrakty Java |
|---|---|---|
| 1 | `/api/v1/auth` — rejestracja, logowanie i wylogowanie. `/api/v1/users/me` — profil, login i hasło. `/api/v1/admin/users` — lista, tworzenie i usuwanie kont, zmiana ról i loginów oraz reset haseł. | `IAuth` — sesje i uwierzytelnianie. `IUserProfile` — profile, administracja kontami i dane kontaktowe. [Przewodnik integracyjny](docs/MODULE_1_INTEGRATION_GUIDE.md) |
| 2 | `GET /api/categories` — kategorie. `POST /api/events` — utworzenie. `GET /api/events/my` — własne wydarzenia. `GET`, `PUT` i `DELETE /api/events/{id}` — szczegóły, edycja i usunięcie. `PATCH /api/events/{id}/publish` i `PATCH /api/events/{id}/archive` — zmiana stanu. | Odczyt wydarzenia po UUID i listowanie opublikowanych wydarzeń, także według zakresu dat. [`EventModuleApi`](src/main/java/pl/eduevent/event/api/EventModuleApi.java) |
| 3 | `GET /api/catalog/events` — wyszukiwanie, filtrowanie i sortowanie opublikowanych wydarzeń. `GET /api/catalog/events/{eventId}` — szczegóły opublikowanego wydarzenia. Oba endpointy są dostępne bez logowania. | `EventProvider` — dane wydarzeń z modułu 2. `OrganizerProvider` — publiczna nazwa organizatora z modułu 1. `AvailabilityProvider` — wolne miejsca obliczane z pojemności wydarzenia i potwierdzonych zapisów z modułu 4. |
| 4 | `POST /api/events/{eventId}/registrations` - utworzenie rejestracji na wydarzenie, `GET /api/events/{eventId}/registrations` - odczyt listy rezerwacji, `DELETE GET /api/events/{eventId}/registrations/me` - zrezygnowanie z rejestracji na wydarzenie, `GET /api/events/{eventId}/registrations/me` - odczyt aktualnej rezerwacji na wydarzenie. | Sprawdzenie czy uczestnik jest zapisany na wydarzenie, odczyt kolejki głównej na wydarzenie oraz odczyt kolejki rezerwowej. [`IEventRegistration`](src/main/java/pl/eduevent/eventRegistration/api/IEventRegistration.java) |
| 5 | `GET /api/calendar` — widok kalendarza (`DZIENNY`, `TYGODNIOWY`, `MIESIECZNY`) dla daty odniesienia z opcjonalnym filtrem `tylkoMoje`. `GET /api/schedule` — harmonogram zalogowanego użytkownika w zakresie `dataOd`–`dataDo` z liczbą wykrytych kolizji. | `KalendarzService` oraz adaptery `IWydarzeniaClient` i `IUzytkownicyClient` — budowanie widoku kalendarza i harmonogramu oraz analiza konfliktów terminu i miejsca na podstawie `EventModuleApi` i `IAuth`. |
| 6 | `GET /api/attendance/events/{eventId}` — lista; `GET /api/attendance/events/{eventId}/summary` — statystyki; `PUT /api/attendance/events/{eventId}/participants/{participantId}` — ręczny status; `POST /api/attendance/events/{eventId}/qr` — wygenerowanie kodu; `POST /api/attendance/confirm` — potwierdzenie tokenem; `GET /api/attendance/my` — własna historia. | `IAttendanceService` — lista, oznaczanie, QR, potwierdzanie, podsumowanie i historia. |
| 7 | `GET /api/notifications/my` — historia własnych powiadomień. `GET /api/notifications/my/unread-count` — liczba nieprzeczytanych. `PATCH /api/notifications/{id}/read` — oznaczenie jako przeczytane. `PATCH /api/notifications/my/read-all` — oznaczenie wszystkich. | `INotificationService` — tworzenie, wysyłka i historia powiadomień oraz kontrakt dla Modułu 4. [Przewodnik integracyjny](docs/MODULE_7_INTEGRATION_GUIDE.md) |

Kategorie oraz szczegóły opublikowanych i zarchiwizowanych wydarzeń są publiczne. Wgląd w szkic i zarządzanie istniejącym wydarzeniem wymagają roli organizatora będącego jego właścicielem lub roli administratora. Publikacja dotyczy szkiców, a archiwizacja opublikowanych wydarzeń.

Dokumentacja HTTP jest dostępna po uruchomieniu backendu w [Swagger UI](http://localhost:8080/swagger-ui.html). Moduł 1 ma też [wersjonowany kontrakt OpenAPI](src/main/resources/static/openapi/module-1.yaml), serwowany pod `/openapi/module-1.yaml`.

`GET /api/events` udostępnia publiczny katalog opublikowanych wydarzeń z nazwiskami organizatorów i liczbą wolnych miejsc.

## Baza danych

Flyway stosuje V1–V4 przy starcie, a Hibernate sprawdza zgodność schematu z encjami. V1 i V2 tworzą schemat oraz dane startowe. V3 dodaje loginy i sesje do istniejących kont z zachowaniem ich UUID. V4 unieważnia sesje po wyłączeniu konta. [Diagram ERD i migracje](docs/database-erd.md)

Na bazie IO z oryginalną historią Flyway V1/V2 zostaną zastosowane V3 i V4. Przed aktualizacją takiej bazy sprawdź na jej kopii, czy adresy e-mail zachowują unikalność po normalizacji. Profil `standalone` obsługuje dotychczasową osobną bazę Modułu 1 i uruchamia funkcje kont.

## Testy

| Zakres | Polecenie |
|---|---|
| Backend — testy jednostkowe i integracyjne | `.\mvnw.cmd clean verify` w PowerShell lub `./mvnw clean verify` w Bash. Testy integracyjne wymagają Dockera dla Testcontainers. |
| Frontend — testy i build | `npm test` oraz `npm run build` w katalogu `frontend` po `npm ci`. |

## Dokumentacja

- [Przewodnik integracyjny Modułu 1](docs/MODULE_1_INTEGRATION_GUIDE.md) opisuje operacje kont oraz sposób użycia sesji i publicznych interfejsów.
- [Diagram ERD](docs/database-erd.md) opisuje wspólny schemat PostgreSQL.
- [Instrukcja frontendu](frontend/README.md) opisuje konfigurację Vite, widoki i nadanie pierwszej roli administratora.

## Autorzy
- Mateusz Muszyński (moduł 3, katalog i wyszukiwanie wydarzeń)
- Krzysztof Cichański (moduł 3, katalog i wyszukiwanie wydarzeń)
- Rafał Janiak (moduł 4 - Zapisy uczestników i lista rezerwowa)
- Natalia Pałczyńska (moduł 4 - Zapisy uczestników i lista rezerwowa)
- Piotr Matuszczyk
- Mateusz Krupa

Projekt realizowany w ramach przedmiotu Inżynieria Oprogramowania w roku akademickim 2026/2027.
