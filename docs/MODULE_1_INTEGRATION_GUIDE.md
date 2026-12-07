# Jak korzystać z API Modułu 1

Frontend wywołuje REST API. Moduły działające w tym samym monolicie wstrzykują interfejsy Java z pakietu `pl.eduevent.users.api`.

## REST API

Lokalny adres backendu to `http://localhost:8080`. We frontendzie z proxy Vite używaj ścieżek względnych, np. `/api/v1/users/me`. Szczegółowe schematy żądań, odpowiedzi i błędów są w [OpenAPI](../src/main/resources/static/openapi/module-1.yaml), dostępnym również pod `GET /openapi/module-1.yaml`.

| Metoda i ścieżka | Dostęp | Pola JSON żądania | Sukces |
|---|---|---|---|
| `POST /api/v1/auth/register` | Publiczny | `login`, `password`, `firstName`, `lastName`, `email` | 201, profil nowego uczestnika |
| `POST /api/v1/auth/login` | Publiczny | `login`, `password` | 200, `sessionId` i `expiresAt` |
| `POST /api/v1/auth/logout` | Sesja | — | 204 |
| `GET /api/v1/users/me` | Sesja | — | 200, własny profil i aktualna rola |
| `PATCH /api/v1/users/me` | Sesja | `firstName`, `lastName`, `email` | 204 |
| `PATCH /api/v1/users/me/login` | Sesja | `newLogin` | 204 |
| `PATCH /api/v1/users/me/password` | Sesja | `oldPassword`, `newPassword` | 204 |
| `GET /api/v1/admin/users` | Sesja z rolą `ADMIN` | — | 200, lista kont |
| `POST /api/v1/admin/users` | Sesja z rolą `ADMIN` | `login`, `password`, `firstName`, `lastName`, `email` | 201, profil nowego uczestnika |
| `PATCH /api/v1/admin/users/{userId}/login` | Sesja z rolą `ADMIN` | `newLogin` | 204 |
| `PATCH /api/v1/admin/users/{userId}/password` | Sesja z rolą `ADMIN` | `newPassword` | 204, sesje konta tracą ważność |
| `DELETE /api/v1/admin/users/{userId}` | Sesja z rolą `ADMIN` | — | 204, konto i jego sesje usunięte |
| `PATCH /api/v1/admin/users/{userId}/role` | Sesja z rolą `ADMIN` | `role` | 204 |

Reset hasła administratora nie wymaga starego hasła. Kolejne logowanie wymaga nowego hasła. Usunięcie konta z powiązaniem chronionym przez bazę, np. z wydarzeniem organizatora, zwraca `409` i pozostawia konto wraz z sesjami.

Imię i nazwisko muszą mieć po 3–50 liter, w tym mogą zawierać polskie litery. Nowe hasło musi mieć od 8 do 32 znaków. Hasło z wieloma emoji lub innymi znakami spoza podstawowego alfabetu może wymagać skrócenia.

Pola wymienione w tabeli są obowiązkowe. Dla żądań z treścią ustaw `Content-Type: application/json`. Profil i wpis na liście kont zawierają `id`, `login`, `firstName`, `lastName`, `email` i `role`. Role to `ADMIN`, `ORGANIZER` i `PARTICIPANT`. Parametr `userId` w ścieżce oznacza UUID konta. Odpowiedź 204 ma puste body.

### Logowanie i użycie sesji

1. Po rejestracji wykonaj osobne żądanie logowania i odbierz `sessionId`.
2. W każdym żądaniu chronionym ustaw `Authorization: Bearer <sessionId>`. Po logowaniu i przy odtwarzaniu sesji pobierz `GET /api/v1/users/me`, aby ustalić tożsamość i aktualną rolę.
3. Po wylogowaniu usuń bieżący token z klienta. Po zmianie hasła wszystkie sesje konta tracą ważność. Wyłączenie konta blokuje logowanie i unieważnia sesje. Po ponownej aktywacji użytkownik musi zalogować się ponownie.

```js
async function getOwnProfile(sessionId) {
  const response = await fetch('/api/v1/users/me', {
    headers: { Authorization: `Bearer ${sessionId}` }
  });
  if (response.status === 401) return null;
  if (!response.ok) throw new Error(`HTTP ${response.status}`);
  return response.json();
}
```

Błędy modułu mają format `application/problem+json`. Używaj statusu HTTP do sterowania przepływem. **400** oznacza błędne dane, **401** błędne poświadczenia lub brak ważnej sesji, **403** brak uprawnień, **404** brak wskazanego konta przy zmianie roli, a **409** konflikt loginu lub e-maila. Jeśli zmiana hasła zwróci 401, sprawdź profil z tym samym tokenem. 200 wskazuje błędne stare hasło, a 401 z profilu oznacza konieczność ponownego logowania.

## Interfejsy Java

W komponencie Springa wstrzyknij [`IAuth`](../src/main/java/pl/eduevent/users/api/IAuth.java) i [`IUserProfile`](../src/main/java/pl/eduevent/users/api/IUserProfile.java) przez konstruktor. W tym samym pakiecie znajdują się DTO, `Role` i wyjątki kontraktowe.

| Interfejs i metody | Kiedy użyć |
|---|---|
| `IAuth.register`, `login`, `logout` | Utworzenie konta uczestnika oraz rozpoczęcie i zakończenie sesji |
| `IAuth.validateSession(UUID sessionId)` | Ustalenie tożsamości przed operacją chronioną. Zwraca `AuthenticatedUserDto` z UUID konta i aktualną rolą. |
| `IUserProfile.getOwnProfile`, `updateProfile`, `changeLogin`, `changePassword` | Odczyt lub zmiana danych właściciela sesji |
| `IUserProfile.getAllUsers`, `changeUserRole` | Lista kont i zmiana roli przez aktualnego administratora |
| `IUserProfile.createUser`, `changeUserLogin`, `resetUserPassword`, `deleteUser` | Tworzenie, zmiana danych logowania i usuwanie kont przez aktualnego administratora |
| `IUserProfile.findUserName`, `findUserNames`, `findUserContact` | Odczyt imion, nazwisk i adresu e-mail dla zaufanego modułu. Brak konta daje pusty `Optional` lub pominięcie w wyniku zbiorczym. |

```java
import java.util.UUID;
import org.springframework.stereotype.Component;
import pl.eduevent.users.api.AuthenticatedUserDto;
import pl.eduevent.users.api.IAuth;
import pl.eduevent.users.api.IUserProfile;

@Component
class AccountAccess {
    private final IAuth auth;
    private final IUserProfile profiles;

    AccountAccess(IAuth auth, IUserProfile profiles) {
        this.auth = auth;
        this.profiles = profiles;
    }

    AuthenticatedUserDto caller(UUID sessionId) {
        return auth.validateSession(sessionId);
    }

    String displayName(UUID userId) {
        return profiles.findUserName(userId)
                .map(user -> user.firstName() + " " + user.lastName())
                .orElse("Użytkownik");
    }
}
```

`InvalidSessionException` oznacza brak ważnej sesji, a `AccessDeniedException` brak uprawnień do operacji konta. Po walidacji sesji moduł wywołujący sam sprawdza prawo użytkownika do swojego zasobu, np. wydarzenia lub raportu. W rekordach biznesowych przechowuj UUID **konta**, odczytany przez `validateSession(sessionId).id()`.
