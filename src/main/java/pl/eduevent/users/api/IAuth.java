package pl.eduevent.users.api;

import java.util.UUID;

/** Punkt integracji uwierzytelniania we wspólnej aplikacji EduEvent. */
public interface IAuth {
    /** Tworzy uczestnika. Utworzenie sesji wymaga osobnego logowania. */
    UserProfileDto register(RegisterRequest request);

    /** Zwraca poświadczenie nowej sesji lub zgłasza InvalidCredentialsException. */
    SessionDto login(String login, String password);

    void logout(UUID sessionId);

    /** Odczytuje aktualną rolę konta. Nieważna sesja powoduje InvalidSessionException. */
    AuthenticatedUserDto validateSession(UUID sessionId);
}
