import test from 'node:test';
import assert from 'node:assert/strict';
import {
  ApiError,
  FILTER_TYPES,
  SORT_ORDERS,
  buildCatalogQueryString,
  createCatalogApi
} from './catalogApi.js';

function jsonResponse(status, body, contentType = 'application/json') {
  return {
    ok: status >= 200 && status < 300,
    status,
    headers: {
      get: (name) => (name.toLowerCase() === 'content-type' ? contentType : null)
    },
    json: async () => body
  };
}

test('buildCatalogQueryString pomija puste pola i niepełny filtr', () => {
  assert.equal(buildCatalogQueryString(), '');
  assert.equal(
    buildCatalogQueryString({
      keyword: '   ',
      filter: { type: FILTER_TYPES.LOCATION, value: '  ' }
    }),
    ''
  );
});

test('buildCatalogQueryString buduje parametry zgodne z CatalogQuery', () => {
  const qs = buildCatalogQueryString({
    keyword: '  AI warsztaty ',
    filter: { type: FILTER_TYPES.AVAILABILITY, value: 'AVAILABLE' },
    sortOrder: SORT_ORDERS.DATE_ASC
  });

  assert.equal(
    qs,
    '?keyword=AI+warsztaty&filter.type=AVAILABILITY&filter.value=AVAILABLE&sortOrder=DATE_ASC'
  );
});

test('searchEvents wywołuje GET /api/catalog/events z parametrami zapytania', async () => {
  let capturedUrl = null;
  const sampleResult = [
    {
      event: { id: 'e-1', title: 'Wykład z IO', status: 'PUBLISHED' },
      organizer: { id: 'u-1', displayName: 'Jan Kowalski' },
      availableSeats: 12
    }
  ];

  const api = createCatalogApi('/api', async (url) => {
    capturedUrl = url;
    return jsonResponse(200, sampleResult);
  });

  const events = await api.searchEvents({
    keyword: 'Wykład',
    filter: { type: FILTER_TYPES.DATE, value: '2026-05-10' },
    sortOrder: SORT_ORDERS.TITLE_ASC
  });

  assert.equal(
    capturedUrl,
    '/api/catalog/events?keyword=Wyk%C5%82ad&filter.type=DATE&filter.value=2026-05-10&sortOrder=TITLE_ASC'
  );
  assert.deepEqual(events, sampleResult);
});

test('getEventDetails rzuca ApiError 404 gdy wydarzenie nie istnieje lub nie jest opublikowane', async () => {
  const api = createCatalogApi('/api', async (url) => {
    assert.equal(url, '/api/catalog/events/missing-id');
    return jsonResponse(
      404,
      { detail: 'Nie znaleziono opublikowanego wydarzenia' },
      'application/problem+json'
    );
  });

  await assert.rejects(
    () => api.getEventDetails('missing-id'),
    (err) => {
      assert.ok(err instanceof ApiError);
      assert.equal(err.status, 404);
      assert.equal(err.message, 'Nie znaleziono opublikowanego wydarzenia');
      return true;
    }
  );
});
