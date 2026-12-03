import assert from 'node:assert/strict';
import test from 'node:test';
import { filterCatalog } from './catalogFilters.js';

const events = [
  { title: 'Warsztat', description: 'Nauka programowania', date: '2027-01-10', time: '10:00',
    category: { id: 'workshop' }, organizerId: 'anna', organizerName: 'Anna Żak', availableSeats: 0 },
  { title: 'Seminarium', description: 'Fizyka', date: '2027-01-12', time: '12:00',
    category: { id: 'lecture' }, organizerId: 'jan', organizerName: 'Jan Lis', availableSeats: 10 }
];

test('łączy słowa kluczowe z filtrami, a daty graniczne są wliczane', () => {
  const filters = { from: '2027-01-10', to: '2027-01-10', category: 'workshop',
    organizer: 'anna', availability: 'full' };
  assert.deepEqual(filterCatalog(events, 'PROGRAMOWANIA żak', filters), [events[0]]);
  for (const [field, value] of Object.entries({
    from: '2027-01-11', to: '2027-01-09', category: 'lecture', organizer: 'jan', availability: 'available'
  })) {
    assert.deepEqual(filterCatalog(events, 'programowania', { ...filters, [field]: value }), []);
  }
});

test('sortuje po terminie, tytule i wolnych miejscach', () => {
  assert.deepEqual(filterCatalog(events, '', { sort: 'date' }), events);
  for (const sort of ['newest', 'title', 'seats']) {
    assert.deepEqual(filterCatalog(events, '', { sort }), [events[1], events[0]]);
  }
});
