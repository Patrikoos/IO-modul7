package pl.eduevent.users.domain;

import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;
import pl.eduevent.users.api.InvalidInputException;

public final class UserValidation {
    private static final Pattern LOGIN_CHARACTERS = Pattern.compile("[a-zA-Z0-9._-]+");
    private static final String ATOM = "[a-zA-Z0-9!#$%&'*+/=?^_`{|}~-]+";
    private static final String LABEL = "[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?";
    private static final Pattern EMAIL = Pattern.compile(ATOM + "(?:\\." + ATOM + ")*@" + LABEL + "(?:\\." + LABEL + ")+");
    private static final int MAX_NEW_PASSWORD_LENGTH = 32;
    private static final int BCRYPT_LIMIT = 72;

    private UserValidation() { }

    public static String login(String value) {
        return validateLogin(value, 50);
    }

    public static String existingLogin(String value) {
        return validateLogin(value, 64);
    }

    private static String validateLogin(String value, int maxLength) {
        String login = value == null ? "" : value.strip();
        if (login.length() < 3 || login.length() > maxLength || !LOGIN_CHARACTERS.matcher(login).matches()) {
            throw new InvalidInputException("Minimum 3, a maksimum " + maxLength + " znaków.");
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
        String name = value == null ? "" : Normalizer.normalize(value.strip(), Normalizer.Form.NFC);
        int length = name.codePointCount(0, name.length());
        if (length < 3 || length > 50 || !name.codePoints().allMatch(Character::isLetter)) {
            throw new InvalidInputException("Imię i nazwisko muszą mieć min 3 a maksimum 50 liter.");
        }
        return name;
    }

    public static String password(String value) {
        if (value == null || value.isEmpty()) {
            throw new InvalidInputException("Podaj hasło.");
        }
        if (value.length() > 2 * MAX_NEW_PASSWORD_LENGTH) {
            throw new InvalidInputException("Hasło jest za długie. Wybierz krótsze hasło.");
        }
        int length = value.codePointCount(0, value.length());
        if (length < 8 || length > MAX_NEW_PASSWORD_LENGTH) {
            throw new InvalidInputException("Hasło musi mieć od 8 do 32 znaków.");
        }
        if (hasInvalidPasswordCharacters(value)) {
            throw new InvalidInputException("Hasło zawiera niedozwolone znaki.");
        }
        if (!fitsBcrypt(value)) {
            throw new InvalidInputException("Hasło jest za długie. Wybierz krótsze hasło.");
        }
        return value;
    }

    private static boolean fitsBcrypt(String value) {
        return value.getBytes(StandardCharsets.UTF_8).length <= BCRYPT_LIMIT;
    }

    public static boolean canVerifyPassword(String value) {
        return value != null && !value.isEmpty() && value.length() <= BCRYPT_LIMIT
                && !hasInvalidPasswordCharacters(value) && fitsBcrypt(value);
    }

    private static boolean hasInvalidPasswordCharacters(String value) {
        return value.codePoints().anyMatch(c -> c == 0 || isSurrogate(c));
    }

    private static boolean isSurrogate(int codePoint) {
        return codePoint >= Character.MIN_SURROGATE && codePoint <= Character.MAX_SURROGATE;
    }
}
