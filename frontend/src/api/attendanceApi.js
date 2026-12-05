const DEFAULT_API_BASE_URL =
  (typeof import.meta !== 'undefined' && import.meta.env?.VITE_API_BASE_URL) || '/api';

export class AttendanceApiError extends Error {
  constructor(status, message, fieldErrors = {}) {
    super(message || 'Wystąpił nieoczekiwany błąd serwera.');
    this.name = 'AttendanceApiError';
    this.status = status;
    this.fieldErrors = fieldErrors;
  }
}

export function createAttendanceApi(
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
      throw new AttendanceApiError(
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
      throw new AttendanceApiError(
        response.status,
        data?.message || data?.detail || `Błąd HTTP ${response.status}`,
        data?.fieldErrors || {}
      );
    }
    return data;
  }

  const request = (path, options) => withSession((sessionId) => send(path, options, sessionId));

  return {
    getAttendanceList: (eventId) => request(`/attendance/events/${encodeURIComponent(eventId)}`),
    getSummary: (eventId) => request(`/attendance/events/${encodeURIComponent(eventId)}/summary`),
    markAttendance: (eventId, participantId, status) => request(
      `/attendance/events/${encodeURIComponent(eventId)}/participants/${encodeURIComponent(participantId)}`,
      { method: 'PUT', body: JSON.stringify({ status }) }
    ),
    generateQrCode: (eventId, expiresAt) => request(
      `/attendance/events/${encodeURIComponent(eventId)}/qr`,
      { method: 'POST', body: JSON.stringify({ expiresAt }) }
    ),
    confirmAttendance: (token) => request('/attendance/confirm', {
      method: 'POST', body: JSON.stringify({ token })
    }),
    getOwnHistory: () => request('/attendance/my')
  };
}
