// Odwzorowanie reguł z UserValidation.java, żeby błąd wskazać przy konkretnym polu.
// Backend zwraca przy 400 jeden komunikat bez nazwy pola i pozostaje źródłem prawdy.
// shortcut: trim() usuwa nieco inny zestaw białych znaków niż Java strip() (np. NBSP); serwer i tak waliduje ponownie.

const LOGIN = /^[a-zA-Z0-9._-]{3,50}$/;
const ATOM = "[a-zA-Z0-9!#$%&'*+/=?^_`{|}~-]+";
const LABEL = '[a-zA-Z0-9](?:[a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?';
const EMAIL = new RegExp(`^${ATOM}(?:\\.${ATOM})*@${LABEL}(?:\\.${LABEL})+$`);
const NAME = /^\p{L}{3,50}$/u;
const MAX_NEW_PASSWORD_LENGTH = 32;
const BCRYPT_LIMIT = 72;

const codePoints = (value) => [...value].length;

export function validateLogin(value) {
  return LOGIN.test(value.trim())
    ? ''
    : 'Minimum 3, a maksimum 50 znaków.';
}

export function validateEmail(value) {
  const email = value.trim();
  if (!email) return 'Podaj adres e-mail.';
  return email.length <= 254 && email.indexOf('@') <= 64 && EMAIL.test(email)
    ? ''
    : 'Niepoprawny adres e-mail.';
}

export function validateName(value) {
  return NAME.test(value.trim().normalize('NFC'))
    ? ''
    : 'Imię i nazwisko muszą mieć min 3 a maksimum 50 liter.';
}

function validatePasswordCharacters(value) {
  if (!value) return 'Podaj hasło.';
  if (value.includes('\u0000') || !value.isWellFormed()) {
    return 'Hasło zawiera niedozwolone znaki.';
  }
  return '';
}

function validateBcryptLength(value) {
  return new TextEncoder().encode(value).length > BCRYPT_LIMIT
    ? 'Hasło jest za długie. Wybierz krótsze hasło.'
    : '';
}

export function validateExistingPassword(value) {
  return validatePasswordCharacters(value) || validateBcryptLength(value);
}

export function validateNewPassword(value) {
  const length = codePoints(value);
  return validatePasswordCharacters(value)
    || (length < 8 || length > MAX_NEW_PASSWORD_LENGTH ? 'Hasło musi mieć od 8 do 32 znaków.' : '')
    || validateBcryptLength(value);
}

// rules: { pole: (wartość) => komunikat | '' } → obiekt tylko z błędnymi polami
export function collectErrors(values, rules) {
  const errors = {};
  for (const [field, rule] of Object.entries(rules)) {
    const message = rule(values[field] ?? '');
    if (message) errors[field] = message;
  }
  return errors;
}
