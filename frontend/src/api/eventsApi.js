const DEFAULT_API_BASE_URL =
  (typeof import.meta !== 'undefined' && import.meta.env?.VITE_API_BASE_URL) ||
  '/api';

let authHeadersProvider = () => ({});

/**
 * Pozwala na przekazanie nagłówków sesji/autoryzacji z zewnętrznego modułu kont (Moduł 1),
 * np. setAuthHeadersProvider(() => ({ Authorization: `Bearer ${token}` })).
 */
export function setAuthHeadersProvider(provider) {
  authHeadersProvider = typeof provider === 'function' ? provider : () => ({});
}

export class ApiError extends Error {
  constructor(status, message, fieldErrors = {}) {
    super(message || 'Wystąpił nieoczekiwany błąd serwera.');
    this.name = 'ApiError';
    this.status = status;
    this.fieldErrors = fieldErrors;
  }
}

export function createEventsApi(
  baseUrl = DEFAULT_API_BASE_URL,
  fetchImpl = fetch,
  getHeaders = () => authHeadersProvider(),
  withSession = (operation) => operation()
) {
  async function send(path, options, sessionId) {
    let response;
    try {
      response = await fetchImpl(`${baseUrl}${path}`, {
        credentials: 'include',
        ...options,
        headers: {
          'Content-Type': 'application/json',
          ...(getHeaders() || {}),
          ...(sessionId ? { Authorization: `Bearer ${sessionId}` } : {}),
          ...(options.headers || {})
        }
      });
    } catch {
      throw new ApiError(
        0,
        'Nie można połączyć się z backendem (/api). Upewnij się, że Spring Boot jest uruchomiony.'
      );
    }

    if (response.status === 204) {
      return null;
    }

    const contentType = response.headers.get('content-type') || '';
    const data = (contentType.includes('application/json') || contentType.includes('+json'))
      ? await response.json()
      : null;

    if (!response.ok) {
      throw new ApiError(
        response.status,
        data?.message || data?.detail || `Błąd HTTP ${response.status}`,
        data?.fieldErrors || {}
      );
    }

    return data;
  }

  const request = (path, options = {}) => withSession((sessionId) => send(path, options, sessionId));

  return {
    getPublishedEvents: () => request('/events'),
    getCategories: () => request('/categories'),
    getMyEvents: () => request('/events/my'),
    getEventById: (id) => request(`/events/${id}`),
    createEvent: (payload) =>
      request('/events', {
        method: 'POST',
        body: JSON.stringify(payload)
      }),
    updateEvent: (id, payload) =>
      request(`/events/${id}`, {
        method: 'PUT',
        body: JSON.stringify(payload)
      }),
    publishEvent: (id) =>
      request(`/events/${id}/publish`, {
        method: 'PATCH'
      }),
    archiveEvent: (id) =>
      request(`/events/${id}/archive`, {
        method: 'PATCH'
      }),
    deleteEvent: (id) =>
      request(`/events/${id}`, {
        method: 'DELETE'
      }),
    getMyRegistration: (eventId) =>
        request(`/events/${eventId}/registrations/me`),
    registerForEvent: (eventId) =>
        request(`/events/${eventId}/registrations`, {
          method: 'POST'
        }),
    cancelRegistration: (eventId) =>
        request(`/events/${eventId}/registrations/me`, {
          method: 'DELETE'
        }),
    getEventRegistrations: (eventId) =>
        request(`/events/${eventId}/registrations`),
    promoteRegistration: (eventId, userId) =>
        request(`/events/${eventId}/registrations/${userId}/promote`, {
            method: 'POST'
        }),
  };
}

export const eventsApi = createEventsApi();
