import assert from 'node:assert/strict';
import test from 'node:test';
import { shouldCloseOnBackdropClick } from './modalBackdrop.js';

test('zamyka modal po kliknięciu rozpoczętym i zakończonym na tle', () => {
  const backdrop = {};

  assert.equal(shouldCloseOnBackdropClick({ target: backdrop, currentTarget: backdrop }, true, true), true);
});

test('nie zamyka modala po przeciągnięciu z okna na tło', () => {
  const backdrop = {};

  assert.equal(shouldCloseOnBackdropClick({ target: backdrop, currentTarget: backdrop }, false, true), false);
});

test('nie zamyka modala po przeciągnięciu z tła do okna', () => {
  const backdrop = {};

  assert.equal(shouldCloseOnBackdropClick({ target: backdrop, currentTarget: backdrop }, true, false), false);
});

test('nie zamyka modala po kliknięciu wewnątrz okna', () => {
  const backdrop = {};
  const dialog = {};

  assert.equal(shouldCloseOnBackdropClick({ target: dialog, currentTarget: backdrop }, true, true), false);
});