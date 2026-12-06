import assert from 'node:assert/strict';
import test from 'node:test';
import {isEventPast} from './eventRegistration.js';

test('rozpoznaje wydarzenie, które skończyło się przed teraz', () => {
  const now = 1_800_000_000_000;

  assert.equal(isEventPast(new Date(now - 60 * 60 * 1000).toISOString(), 30, now), true);
});

test('nie uznaje trwającego wydarzenia za przeszłe', () => {
  const now = 1_800_000_000_000;

  assert.equal(isEventPast(new Date(now - 30 * 60 * 1000).toISOString(), 60, now), false);
});

test('nie blokuje zapisu na wydarzenie, które jeszcze się nie rozpoczęło', () => {
  const now = 1_800_000_000_000;

  assert.equal(isEventPast(new Date(now + 1).toISOString(), 60, now), false);
});

test('uznaje wydarzenie za przeszłe dokładnie o godzinie zakończenia', () => {
  const now = 1_800_000_000_000;

  assert.equal(isEventPast(new Date(now - 60 * 60 * 1000).toISOString(), 60, now), true);
  assert.equal(isEventPast(new Date(now - 60 * 60 * 1000).toISOString(), 60, now - 1), false);
});

test('nie blokuje zapisu przy brakującym lub niepoprawnym czasie trwania', () => {
  const now = 1_800_000_000_000;

  assert.equal(isEventPast('', 60, now), false);
  assert.equal(isEventPast('niepoprawna-data', 60, now), false);
  assert.equal(isEventPast(new Date(now - 60 * 60 * 1000).toISOString(), null, now), false);
  assert.equal(isEventPast(new Date(now - 60 * 60 * 1000).toISOString(), 0, now), false);
});