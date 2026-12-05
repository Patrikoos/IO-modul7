import assert from 'node:assert/strict';
import test from 'node:test';
import { createNewEventForm } from './eventFormState.js';

test('nowe wydarzenie jest domyślnie oznaczone do natychmiastowej publikacji', () => {
  assert.equal(createNewEventForm().publishImmediately, true);
});