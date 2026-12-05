import test from 'node:test';
import assert from 'node:assert/strict';
import { NotificationsApiError, createNotificationsApi } from './notificationsApi.js';

function jsonResponse(status, body) {
  return {
    ok: status >= 200 && status < 300,
    status,
    headers: {
      get: (name) => (name.toLowerCase() === 'content-type' ? 'application/json' : null)
    },
    json: async () => body
  };
}

test('pobiera własne powiadomienia z nagłówkiem sesji', async () => {
  let captured = null;
  const fetchImpl = async (url, options) => {
    captured = { url, options };
    return jsonResponse(200, [{ id: 'n1', read: false }]);
  };
  const api = createNotificationsApi('/api', fetchImpl, (operation) => operation('session-1'));

  const result = await api.getMyNotifications();

  assert.equal(captured.url, '/api/notifications/my');
  assert.equal(captured.options.headers.Authorization, 'Bearer session-1');
  assert.deepEqual(result, [{ id: 'n1', read: false }]);
});

test('oznacza powiadomienie jako przeczytane metodą PATCH', async () => {
  let captured = null;
  const fetchImpl = async (url, options) => {
    captured = { url, options };
    return jsonResponse(200, { id: 'a/b', read: true });
  };
  const api = createNotificationsApi('/api', fetchImpl);

  await api.markAsRead('a/b');

  assert.equal(captured.url, '/api/notifications/a%2Fb/read');
  assert.equal(captured.options.method, 'PATCH');
});

test('zgłasza błąd z komunikatem z backendu', async () => {
  const fetchImpl = async () => jsonResponse(404, { message: 'Nie znaleziono powiadomienia.' });
  const api = createNotificationsApi('/api', fetchImpl);

  await assert.rejects(api.markAsRead('x'), (err) => {
    assert.ok(err instanceof NotificationsApiError);
    assert.equal(err.status, 404);
    assert.equal(err.message, 'Nie znaleziono powiadomienia.');
    return true;
  });
});
