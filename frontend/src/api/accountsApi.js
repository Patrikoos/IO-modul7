// Ścieżka względna: w dev i preview Vite przekazuje /api do backendu (vite.config.js).
const API_BASE_URL = '/api/v1';

export class ApiError extends Error {
  constructor(status, message) {
    super(message || 'Wystąpił nieoczekiwany błąd serwera.');
    this.name = 'ApiError';
    this.status = status;
  }
}

async function request(path, { method = 'GET', body, sessionId } = {}) {
  const headers = { Accept: 'application/json, application/problem+json' };
  if (body !== undefined) headers['Content-Type'] = 'application/json';
  if (sessionId) headers.Authorization = `Bearer ${sessionId}`;

  let response;
  try {
    response = await fetch(`${API_BASE_URL}${path}`, {
      method,
      headers,
      credentials: 'omit',
      cache: 'no-store',
      body: body === undefined ? undefined : JSON.stringify(body)
    });
  } catch {
    throw new ApiError(
      0,
      'Nie można połączyć się z backendem. Upewnij się, że serwer Modułu 1 jest uruchomiony.'
    );
  }

  if (response.status === 204) {
    return null;
  }

  // Błędy frameworka i proxy (415, 5xx) mogą nie mieć JSON albo mieć inny kształt.
  const contentType = response.headers.get('content-type') || '';
  const data = contentType.includes('json')
    ? await response.json().catch(() => null)
    : null;

  if (!response.ok) {
    const fallback =
      response.status >= 500
        ? 'Serwer nie mógł obsłużyć żądania. Spróbuj ponownie później.'
        : `Błąd HTTP ${response.status}`;
    throw new ApiError(response.status, data?.detail || fallback);
  }

  return data;
}

export const accountsApi = {
  register: (payload) =>
    request('/auth/register', { method: 'POST', body: payload }),
  login: (login, password) =>
    request('/auth/login', { method: 'POST', body: { login, password } }),
  logout: (sessionId) =>
    request('/auth/logout', { method: 'POST', sessionId }),
  getProfile: (sessionId) => request('/users/me', { sessionId }),
  updateProfile: (sessionId, payload) =>
    request('/users/me', { method: 'PATCH', body: payload, sessionId }),
  changeLogin: (sessionId, newLogin) =>
    request('/users/me/login', {
      method: 'PATCH',
      body: { newLogin },
      sessionId
    }),
  changePassword: (sessionId, oldPassword, newPassword) =>
    request('/users/me/password', {
      method: 'PATCH',
      body: { oldPassword, newPassword },
      sessionId
    }),
  getAllUsers: (sessionId) => request('/admin/users', { sessionId }),
  createUser: (sessionId, payload) =>
    request('/admin/users', { method: 'POST', body: payload, sessionId }),
  changeUserLogin: (sessionId, userId, newLogin) =>
    request(`/admin/users/${encodeURIComponent(userId)}/login`, {
      method: 'PATCH', body: { newLogin }, sessionId
    }),
  resetUserPassword: (sessionId, userId, newPassword) =>
    request(`/admin/users/${encodeURIComponent(userId)}/password`, {
      method: 'PATCH', body: { newPassword }, sessionId
    }),
  deleteUser: (sessionId, userId) =>
    request(`/admin/users/${encodeURIComponent(userId)}`, { method: 'DELETE', sessionId }),
  changeUserRole: (sessionId, userId, role) =>
    request(`/admin/users/${encodeURIComponent(userId)}/role`, {
      method: 'PATCH',
      body: { role },
      sessionId
    })
};
