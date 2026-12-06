import test from 'node:test';
import assert from 'node:assert/strict';
import { ApiError, createEventsApi } from './eventsApi.js';

function jsonResponse(status, body) {
  return {
    ok: status >= 200 && status < 300,
    status,
    headers: {
      get: (name) =>
        name.toLowerCase() === 'content-type' ? 'application/json' : null
    },
    json: async () => body
  };
}

test('używa domyślnie względnego prefiksu /api i przekazuje nagłówki sesji', async () => {
  let capturedUrl = null;
  let capturedOptions = null;

  const mockFetch = async (url, options) => {
    capturedUrl = url;
    capturedOptions = options;
    return jsonResponse(200, [{ id: '1', name: 'Wykład' }]);
  };

  const api = createEventsApi('/api', mockFetch, () => ({
    Authorization: 'Bearer test-token'
  }));

  const categories = await api.getCategories();

  assert.equal(capturedUrl, '/api/categories');
  assert.equal(capturedOptions.credentials, 'include');
  assert.equal(capturedOptions.headers.Authorization, 'Bearer test-token');
  assert.equal(categories.length, 1);
});

test('DELETE zwraca null dla statusu 204 No Content', async () => {
  const mockFetch = async () => ({
    ok: true,
    status: 204,
    headers: { get: () => null }
  });

  const api = createEventsApi('/api', mockFetch);
  const result = await api.deleteEvent('evt-1');
  assert.equal(result, null);
});

test('GET własnego zapisu zwraca null dla statusu 204 No Content', async () => {
  let capturedUrl = null;
  const mockFetch = async (url) => {
    capturedUrl = url;
    return {
      ok: true,
      status: 204,
      headers: { get: () => null }
    };
  };

  const api = createEventsApi('/api', mockFetch);
  const result = await api.getMyRegistration('evt-1');

  assert.equal(capturedUrl, '/api/events/evt-1/registrations/me');
  assert.equal(result, null);
});

test('zapisuje uczestnika na wydarzenie przez POST z aktualną sesją', async () => {
  let capturedUrl = null;
  let capturedOptions = null;
  const registration = {
    eventId: 'evt-1',
    userId: 'user-1',
    status: 'CONFIRMED',
    waitlistPosition: null
  };
  const mockFetch = async (url, options) => {
    capturedUrl = url;
    capturedOptions = options;
    return jsonResponse(201, registration);
  };
  const withSession = (operation) => operation('shared-session');
  const api = createEventsApi('/api', mockFetch, () => ({}), withSession);

  const result = await api.registerForEvent('evt-1');

  assert.equal(capturedUrl, '/api/events/evt-1/registrations');
  assert.equal(capturedOptions.method, 'POST');
  assert.equal(capturedOptions.headers.Authorization, 'Bearer shared-session');
  assert.deepEqual(result, registration);
});

test('rzuca ApiError ze statusem i fieldErrors przy błędzie 400/403', async () => {
  const mockFetch = async () =>
    jsonResponse(400, {
      message: 'Błąd walidacji danych wejściowych.',
      fieldErrors: { title: 'Tytuł wydarzenia jest wymagany' }
    });

  const api = createEventsApi('/api', mockFetch);

  await assert.rejects(
    () => api.createEvent({}),
    (err) => {
      assert.ok(err instanceof ApiError);
      assert.equal(err.status, 400);
      assert.equal(err.fieldErrors.title, 'Tytuł wydarzenia jest wymagany');
      return true;
    }
  );
});

test('używa tokena ze wspólnej sesji i przekazuje błąd ProblemDetail', async () => {
  const mockFetch = async (url, options) => {
    assert.equal(url, '/api/events/my');
    assert.equal(options.headers.Authorization, 'Bearer shared-session');
    return {
      ...jsonResponse(401, { detail: 'Sesja wygasła' }),
      headers: { get: () => 'application/problem+json' }
    };
  };
  const withSession = (operation) => operation('shared-session');
  const api = createEventsApi('/api', mockFetch, () => ({}), withSession);

  await assert.rejects(api.getMyEvents(), { status: 401, message: 'Sesja wygasła' });
});
