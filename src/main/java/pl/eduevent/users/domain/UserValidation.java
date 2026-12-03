package pl.eduevent.users.domain;

import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.regex.Pattern;
import pl.eduevent.users.api.InvalidInputException;

public final class UserValidation {
    private static final Pattern LOGIN = Pattern.compile("[a-zA-Z0-9._-]{3,64}");
    private static final String ATOM = "[a-zA-Z0-9!#$%&'*+/=?^_`{|}~-]+";
    private static final String LABEL = "[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?";
    private static final Pattern EMAIL = Pattern.compile(ATOM + "(?:\\." + ATOM + ")*@" + LABEL + "(?:\\." + LABEL + ")+");
    private static final int MAX_PASSWORD_LENGTH = 128;

    private UserValidation() { }

    public static String login(String value) {
        String login = value == null ? "" : value.strip();
        if (!LOGIN.matcher(login).matches()) {
            throw new InvalidInputException("Login musi zawierać od 3 do 64 liter ASCII, cyfr, kropek, myślników lub podkreśleń.");
        }
        return login.toLowerCase(Locale.ROOT);
    }

    public static String email(String value) {
        String email = value == null ? "" : value.strip();
        if (email.length() > 254 || email.indexOf('@') > 64 || !EMAIL.matcher(email).matches()) {
            throw new InvalidInputException("Niepoprawny adres e-mail.");
        }
        return email.toLowerCase(Locale.ROOT);
    }

    public static String name(String value) {
        String name = value == null ? "" : value.strip();
        if (name.codePoints().allMatch(Character::isSpaceChar)
                || name.codePointCount(0, name.length()) > 100
                || name.codePoints().anyMatch(c -> Character.isISOControl(c) || isSurrogate(c))) {
            throw new InvalidInputException("Imię i nazwisko muszą mieć od 1 do 100 znaków bez znaków sterujących.");
        }
        return name;
    }

    public static String password(String value) {
        if (!canVerifyPassword(value) || value.codePointCount(0, value.length()) < 8 || !fitsBcrypt(value)) {
            throw new InvalidInputException("Hasło musi mieć co najmniej 8 znaków i najwyżej 72 bajty UTF-8.");
        }
        return value;
    }

    static boolean fitsBcrypt(String value) {
        return value.getBytes(StandardCharsets.UTF_8).length <= 72;
    }

    public static boolean canVerifyPassword(String value) {
        // A Unicode code point occupies at most two UTF-16 units.
        return value != null && !value.isEmpty() && value.length() <= 2 * MAX_PASSWORD_LENGTH
                && value.codePointCount(0, value.length()) <= MAX_PASSWORD_LENGTH
                && value.codePoints().noneMatch(c -> c == 0 || isSurrogate(c));
    }

    private static boolean isSurrogate(int codePoint) {
        return codePoint >= Character.MIN_SURROGATE && codePoint <= Character.MAX_SURROGATE;
    }
}
