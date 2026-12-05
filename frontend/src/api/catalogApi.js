const DEFAULT_API_BASE_URL =
  (typeof import.meta !== 'undefined' && import.meta.env?.VITE_API_BASE_URL) ||
  '/api';

export const FILTER_TYPES = Object.freeze({
  DATE: 'DATE',
  CATEGORY: 'CATEGORY',
  ORGANIZER: 'ORGANIZER',
  LOCATION: 'LOCATION',
  AVAILABILITY: 'AVAILABILITY'
});

export const SORT_ORDERS = Object.freeze({
  DATE_ASC: 'DATE_ASC',
  DATE_DESC: 'DATE_DESC',
  TITLE_ASC: 'TITLE_ASC',
  TITLE_DESC: 'TITLE_DESC'
});

export class ApiError extends Error {
  constructor(status, message) {
    super(message || 'Wystąpił nieoczekiwany błąd serwera.');
    this.name = 'ApiError';
    this.status = status;
  }
}

/**
 * Buduje query string zgodny z @ModelAttribute CatalogQuery w Spring Boot:
 * - keyword (opcjonalny)
 * - filter.type i filter.value (wysyłane wyłącznie razem, maksymalnie 1 filtr)
 * - sortOrder (DATE_ASC | DATE_DESC | TITLE_ASC | TITLE_DESC)
 */
export function buildCatalogQueryString({ keyword = '', filter = null, sortOrder = '' } = {}) {
  const params = new URLSearchParams();

  const trimmedKeyword = String(keyword ?? '').trim();
  if (trimmedKeyword) {
    params.set('keyword', trimmedKeyword);
  }

  const filterType = String(filter?.type ?? '').trim();
  const filterValue = String(filter?.value ?? '').trim();
  if (filterType && filterValue) {
    params.set('filter.type', filterType);
    params.set('filter.value', filterValue);
  }

  const trimmedSort = String(sortOrder ?? '').trim();
  if (trimmedSort) {
    params.set('sortOrder', trimmedSort);
  }

  const qs = params.toString();
  return qs ? `?${qs}` : '';
}

export function createCatalogApi(
  baseUrl = DEFAULT_API_BASE_URL,
  fetchImpl = fetch
) {
  async function request(path) {
    let response;
    try {
      response = await fetchImpl(`${baseUrl}${path}`, {
        method: 'GET',
        headers: {
          Accept: 'application/json, application/problem+json'
        },
        credentials: 'include'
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
    const data = contentType.includes('json')
      ? await response.json().catch(() => null)
      : null;

    if (!response.ok) {
      const defaultMessage =
        response.status === 404
          ? 'Nie znaleziono opublikowanego wydarzenia.'
          : `Błąd HTTP ${response.status}`;

      throw new ApiError(
        response.status,
        data?.message || data?.detail || defaultMessage
      );
    }

    return data;
  }

  return {
    /**
     * Wyszukiwanie, filtrowanie i sortowanie opublikowanych wydarzeń.
     * Odpowiada metodzie CatalogController.search(query).
     */
    searchEvents: (query = {}) =>
      request(`/catalog/events${buildCatalogQueryString(query)}`),

    /**
     * Pobranie szczegółów pojedynczego opublikowanego wydarzenia.
     * Odpowiada metodzie CatalogController.getEventDetails(eventId).
     */
    getEventDetails: (eventId) => {
      if (!eventId) {
        return Promise.reject(new ApiError(400, 'Brak identyfikatora wydarzenia.'));
      }
      return request(`/catalog/events/${encodeURIComponent(eventId)}`);
    },

    /**
     * Pobranie publicznej listy kategorii (do listy rozwijanej filtra CATEGORY).
     */
    getCategories: () => request('/categories')
  };
}

export const catalogApi = createCatalogApi();
