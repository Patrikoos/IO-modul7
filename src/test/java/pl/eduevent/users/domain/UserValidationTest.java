package pl.eduevent.users.domain;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import pl.eduevent.users.api.InvalidInputException;

class UserValidationTest {
    @Test
    void canonicalizesIdentifiersAndTrimsNames() {
        assertEquals("ania.test_2-3", UserValidation.login(" Ania.Test_2-3 "));
        assertEquals("j.o'neil+praca@example.edu.pl", UserValidation.email(" J.O'Neil+Praca@Example.EDU.PL "));
        assertEquals("Żółć", UserValidation.name("  Z\u0307ółć  "));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"ab", "a bc", "a/b", "ąbc"})
    void rejectsInvalidLogin(String login) {
        assertThrows(InvalidInputException.class, () -> UserValidation.login(login));
    }

    @Test
    void enforcesBoundariesForLoginAndEmail() {
        assertEquals(50, UserValidation.login("a".repeat(50)).length());
        assertThrows(InvalidInputException.class, () -> UserValidation.login("a".repeat(51)));
        assertEquals(64, UserValidation.existingLogin("A".repeat(64)).length());
        assertThrows(InvalidInputException.class, () -> UserValidation.existingLogin("a".repeat(65)));
        String local = "x".repeat(64);
        String label = "d".repeat(63);
        String email = local + "@" + label + "." + label + "." + "s".repeat(61);
        assertEquals(254, UserValidation.email(email).length());
        assertThrows(InvalidInputException.class, () -> UserValidation.email(email + "a"));
        assertThrows(InvalidInputException.class, () -> UserValidation.email(local + "a@a.pl"));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {" a ", ".ania@uw.pl", "a..b@uw.pl", "a@@uw.pl", "a b@uw.pl",
            "a@-uw.pl", "a@uw", "a@uw.pl.", "a@uw..pl"})
    void rejectsMalformedEmail(String email) {
        assertThrows(InvalidInputException.class, () -> UserValidation.email(email));
    }

    @Test
    void namesAreMeasuredInUnicodeCodePoints() {
        assertEquals("Żak", UserValidation.name("  Żak  "));
        assertThrows(InvalidInputException.class, () -> UserValidation.name("  Li  "));
        String name = "𠮷".repeat(50);
        assertEquals(name, UserValidation.name(name));
        assertThrows(InvalidInputException.class, () -> UserValidation.name(name + "a"));
        assertThrows(InvalidInputException.class, () -> UserValidation.name("Ann4"));
        assertThrows(InvalidInputException.class, () -> UserValidation.name("Anna-Maria"));
        assertThrows(InvalidInputException.class, () -> UserValidation.name("Anna Maria"));
        assertThrows(InvalidInputException.class, () -> UserValidation.name("Anna😀"));
        assertThrows(InvalidInputException.class, () -> UserValidation.name(" \u00a0 "));
        assertThrows(InvalidInputException.class, () -> UserValidation.name("A\u0000B"));
        assertThrows(InvalidInputException.class, () -> UserValidation.name(String.valueOf(Character.MIN_HIGH_SURROGATE)));
        assertThrows(InvalidInputException.class, () -> UserValidation.name(null));
    }

    @Test
    void passwordsKeepWhitespaceAndAreBoundedInCodePointsAndUtf8Bytes() {
        String password = " ą bcdefghijklm ";
        assertEquals(password, UserValidation.password(password));
        assertEquals("a".repeat(32), UserValidation.password("a".repeat(32)));
        assertThrows(InvalidInputException.class, () -> UserValidation.password("a".repeat(33)));
        assertEquals("😀".repeat(8), UserValidation.password("😀".repeat(8)));
        assertThrows(InvalidInputException.class, () -> UserValidation.password("😀".repeat(7)));
        assertEquals("😀".repeat(18), UserValidation.password("😀".repeat(18)));
        assertThrows(InvalidInputException.class, () -> UserValidation.password("😀".repeat(19)));
        assertThrows(InvalidInputException.class, () -> UserValidation.password(null));
        assertThrows(InvalidInputException.class, () -> UserValidation.password("a".repeat(15) + '\0'));
        assertThrows(InvalidInputException.class, () -> UserValidation.password("a".repeat(15) + Character.MIN_LOW_SURROGATE));
    }
}
