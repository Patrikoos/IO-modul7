# Model bazy danych – EduEvent (PostgreSQL)

Wspólny backend Modułów 1 i 2 używa schematu PostgreSQL po migracjach Flyway V1–V4. Diagram obejmuje również tabele utworzone w V1 z myślą o kolejnych modułach.

| Migracja | Zmiana |
|---|---|
| [V1](../src/main/resources/db/migration/V1__init_schema.sql) | Tworzy tabele kont, wydarzeń i tabele przewidziane dla kolejnych modułów |
| [V2](../src/main/resources/db/migration/V2__seed_initial_data.sql) | Wprowadza kategorie wydarzeń i domyślne ustawienia |
| [V3](../src/main/resources/db/io-integration/V3__extend_users_with_accounts_and_sessions.sql) | Dodaje `users.login`, unikalny indeks znormalizowanego e-maila oraz `user_sessions`. Nadaje istniejącym kontom login `user-<UUID>` i zachowuje ich UUID oraz powiązania z wydarzeniami. |
| [V4](../src/main/resources/db/account-lifecycle/V4__revoke_sessions_when_account_is_disabled.sql) | Unieważnia sesje wyłączonych kont i dodaje wyzwalacz reagujący na wyłączenie konta |

## Diagram ERD

```mermaid
erDiagram
    users ||--o{ user_sessions : "ma sesje (user_id)"
    users ||--o{ events : "organizuje (organizer_id)"
    event_categories ||--o{ events : "kategoryzuje (category_id)"
    events ||--o{ event_registrations : "posiada zapisy"
    users ||--o{ event_registrations : "zapisuje się"
    events ||--o{ attendances : "rejestruje obecność"
    users ||--o{ attendances : "uczestniczy (user_id)"
    users |o--o{ attendances : "potwierdza (confirmed_by)"
    users ||--o{ notifications : "otrzymuje"
    events |o--o{ notifications : "dotyczy (event_id)"

    users {
        UUID id PK
        VARCHAR(64) login UK
        VARCHAR email UK
        VARCHAR password_hash
        VARCHAR first_name
        VARCHAR last_name
        VARCHAR role "ADMIN | ORGANIZER | PARTICIPANT"
        BOOLEAN is_active
        TIMESTAMPTZ created_at
        TIMESTAMPTZ updated_at
    }

    user_sessions {
        UUID id PK
        UUID user_id FK
        TIMESTAMPTZ created_at
        TIMESTAMPTZ expires_at
        BOOLEAN is_active
    }

    event_categories {
        UUID id PK
        VARCHAR name UK
        TEXT description
        TIMESTAMPTZ created_at
    }

    events {
        UUID id PK
        VARCHAR title
        TEXT description
        DATE event_date
        TIME event_time
        INTEGER duration_minutes
        VARCHAR location
        VARCHAR speaker
        INTEGER capacity
        VARCHAR status "DRAFT | PUBLISHED | ARCHIVED"
        UUID organizer_id FK
        UUID category_id FK
        TIMESTAMPTZ created_at
        TIMESTAMPTZ updated_at
    }

    event_registrations {
        UUID id PK
        UUID event_id FK
        UUID user_id FK
        VARCHAR status "CONFIRMED | WAITLIST | CANCELLED"
        INTEGER waitlist_position
        TIMESTAMPTZ registered_at
        TIMESTAMPTZ updated_at
    }

    attendances {
        UUID id PK
        UUID event_id FK
        UUID user_id FK
        BOOLEAN present
        VARCHAR confirmation_method "MANUAL | CODE | QR"
        UUID confirmed_by FK
        TIMESTAMPTZ confirmed_at
    }

    notifications {
        UUID id PK
        UUID user_id FK
        UUID event_id FK
        VARCHAR type
        VARCHAR title
        TEXT message
        BOOLEAN is_read
        TIMESTAMPTZ created_at
    }

    system_settings {
        VARCHAR setting_key PK
        TEXT setting_value
        TEXT description
        TIMESTAMPTZ updated_at
    }
```

## Podział odpowiedzialności za tabele

| Tabela | Główny moduł | Kluczowe ograniczenia i uwagi |
|---|---|---|
| `users` | Moduł 1 (Użytkownicy i autoryzacja) | `login` jest wymagany i unikalny. Składa się z 3–64 znaków z zakresu `a-z`, `0-9` oraz `.`, `_`, `-`. E-mail jest unikalny także po operacji `lower(btrim(email) COLLATE "C")`. |
| `user_sessions` | Moduł 1 (Użytkownicy i autoryzacja) | Każda sesja należy do jednego konta. `expires_at > created_at`. Identyfikator sesji nadaje aplikacja. |
| `event_categories` | Moduł 2 / Moduł 8 (Admin) | Słownik kategorii wydarzeń, wstępnie zasilany przez `V2__seed_initial_data.sql` |
| `events` | Moduł 2 (Zarządzanie wydarzeniami) | `capacity > 0`, `duration_minutes > 0`, statusy `DRAFT`, `PUBLISHED`, `ARCHIVED`. Wymagane są konto organizatora i kategoria. Oba klucze obce używają `ON DELETE RESTRICT`. |
| `event_registrations` | Moduł 4 (Zapisy i lista rezerwowa) | `UNIQUE(event_id, user_id)` blokuje wielokrotny zapis na to samo wydarzenie |
| `attendances` | Moduł 6 (Obecność i frekwencja) | `UNIQUE(event_id, user_id)`; wspiera potwierdzanie ręczne, kodem wydarzenia lub kodem QR |
| `notifications` | Moduł 7 (Powiadomienia) | Przechowuje historię powiadomień wewnątrz systemu wraz ze statusem przeczytania (`is_read`) |
| `system_settings` | Moduł 8 (Panel administracyjny) | Podstawowa konfiguracja systemu w formacie klucz–wartość |

Zmiana `users.is_active` z `true` na `false` ustawia `user_sessions.is_active = false` dla aktywnych sesji tego konta. Ponowna aktywacja konta wymaga nowego logowania.
