const DEFAULT_API_BASE_URL =
  (typeof import.meta !== 'undefined' && import.meta.env?.VITE_API_BASE_URL) || '/api';

export class NotificationsApiError extends Error {
  constructor(status, message, fieldErrors = {}) {
    super(message || 'Wystąpił nieoczekiwany błąd serwera.');
    this.name = 'NotificationsApiError';
    this.status = status;
    this.fieldErrors = fieldErrors;
  }
}

export function createNotificationsApi(
  baseUrl = DEFAULT_API_BASE_URL,
  fetchImpl = fetch,
  withSession = (operation) => operation()
) {
  async function send(path, options = {}, sessionId) {
    let response;
    try {
      response = await fetchImpl(`${baseUrl}${path}`, {
        credentials: 'include',
        ...options,
        headers: {
          Accept: 'application/json',
          'Content-Type': 'application/json',
          ...(sessionId ? { Authorization: `Bearer ${sessionId}` } : {}),
          ...(options.headers || {})
        }
      });
    } catch {
      throw new NotificationsApiError(
        0,
        'Nie można połączyć się z backendem (/api). Upewnij się, że Spring Boot jest uruchomiony.'
      );
    }

    if (response.status === 204) return null;

    const contentType = response.headers.get('content-type') || '';
    const data = contentType.includes('json')
      ? await response.json().catch(() => null)
      : null;
    if (!response.ok) {
      throw new NotificationsApiError(
        response.status,
        data?.message || data?.detail || `Błąd HTTP ${response.status}`,
        data?.fieldErrors || {}
      );
    }
    return data;
  }

  const request = (path, options) => withSession((sessionId) => send(path, options, sessionId));

  return {
    getMyNotifications: () => request('/notifications/my'),
    getUnreadCount: () => request('/notifications/my/unread-count'),
    markAsRead: (notificationId) => request(
      `/notifications/${encodeURIComponent(notificationId)}/read`,
      { method: 'PATCH' }
    ),
    markAllAsRead: () => request('/notifications/my/read-all', { method: 'PATCH' })
  };
}
