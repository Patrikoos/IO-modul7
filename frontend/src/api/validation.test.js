import { test } from 'node:test';
import assert from 'node:assert/strict';
import {
  collectErrors,
  validateEmail,
  validateExistingPassword,
  validateLogin,
  validateName,
  validateNewPassword
} from './validation.js';

const ok = (msg) => assert.equal(msg, '');
const bad = (msg) => assert.notEqual(msg, '');

test('login mirrors backend pattern', () => {
  ok(validateLogin('Anna.Nowak'));
  ok(validateLogin('  a_b-c  '));
  bad(validateLogin('ab'));
  ok(validateLogin('a'.repeat(50)));
  assert.equal(validateLogin('a'.repeat(51)), 'Minimum 3, a maksimum 50 znaków.');
  bad(validateLogin('anna nowak'));
  bad(validateLogin('żaneta'));
});

test('email mirrors backend pattern', () => {
  ok(validateEmail('Anna.Nowak@example.org'));
  bad(validateEmail('anna@localhost'));
  bad(validateEmail('anna..nowak@example.org'));
  bad(validateEmail('anna@-example.org'));
  bad(validateEmail(`${'a'.repeat(65)}@example.org`));
  bad(validateEmail('zażółć@example.org'));
  bad(validateEmail(''));
});

test('names contain 3 to 50 letters, including Polish letters', () => {
  ok(validateName('Żaneta'));
  ok(validateName('  Żak  '));
  bad(validateName('  Li  '));
  ok(validateName('𠮷'.repeat(50)));
  bad(validateName('𠮷'.repeat(51)));
  bad(validateName('Ann4'));
  bad(validateName('Anna-Maria'));
  bad(validateName('Anna Maria'));
  bad(validateName('Anna😀'));
  bad(validateName('   '));
  bad(validateName('An\u0007na'));
  bad(validateName('An\ud800na'));
});

test('new password: at least 8 code points and at most 72 UTF-8 bytes', () => {
  ok(validateNewPassword('a'.repeat(8)));
  ok(validateNewPassword('a'.repeat(32)));
  bad(validateNewPassword('a'.repeat(33)));
  ok(validateNewPassword('😀'.repeat(18)));
  bad(validateNewPassword('a'.repeat(7)));
  bad(validateNewPassword('😀'.repeat(19)));
  bad(validateNewPassword('😀'.repeat(7)));
  bad(validateNewPassword(`${'a'.repeat(8)}\u0000`));
});

test('existing password has no minimum length', () => {
  ok(validateExistingPassword('x'));
  bad(validateExistingPassword(''));
  ok(validateExistingPassword('ż'.repeat(36)));
  bad(validateExistingPassword('ż'.repeat(37)));
});

test('collectErrors keeps only failing fields', () => {
  assert.deepEqual(
    Object.keys(
      collectErrors({ login: 'ok_login', email: 'bad' }, { login: validateLogin, email: validateEmail })
    ),
    ['email']
  );
});
