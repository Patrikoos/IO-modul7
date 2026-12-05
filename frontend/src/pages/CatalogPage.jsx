import React, { useCallback, useEffect, useMemo, useState } from 'react';
import {
  FILTER_TYPES,
  SORT_ORDERS,
  catalogApi as defaultCatalogApi
} from '../api/catalogApi.js';
import { useAuth } from '../auth/AuthProvider.jsx';
import CatalogEventDetailsModal, {
  splitStartTime
} from '../components/CatalogEventDetailsModal.jsx';

const FILTER_OPTIONS = [
  { value: '', label: 'Brak filtra' },
  { value: FILTER_TYPES.DATE, label: 'Data wydarzenia' },
  { value: FILTER_TYPES.CATEGORY, label: 'Kategoria' },
  { value: FILTER_TYPES.ORGANIZER, label: 'Organizator' },
  { value: FILTER_TYPES.LOCATION, label: 'Lokalizacja' },
  { value: FILTER_TYPES.AVAILABILITY, label: 'Dostępność miejsc' }
];

const SORT_OPTIONS = [
  { value: SORT_ORDERS.DATE_ASC, label: 'Data rosnąco (najbliższe)' },
  { value: SORT_ORDERS.DATE_DESC, label: 'Data malejąco (najpóźniejsze)' },
  { value: SORT_ORDERS.TITLE_ASC, label: 'Nazwa rosnąco (A–Z)' },
  { value: SORT_ORDERS.TITLE_DESC, label: 'Nazwa malejąco (Z–A)' }
];

export default function CatalogPage({
  api = defaultCatalogApi,
  onNavigateToEnrollment
}) {
  const auth = useAuth();
  const isAuthenticated = auth.status === 'authenticated';

  const [keyword, setKeyword] = useState('');
  const [debouncedKeyword, setDebouncedKeyword] = useState('');
  const [filterType, setFilterType] = useState('');
  const [filterValue, setFilterValue] = useState('');
  const [debouncedFilterValue, setDebouncedFilterValue] = useState('');
  const [sortOrder, setSortOrder] = useState(SORT_ORDERS.DATE_ASC);

  const [items, setItems] = useState([]);
  const [categories, setCategories] = useState([]);
  const [organizerMap, setOrganizerMap] = useState(() => new Map());
  const [knownLocations, setKnownLocations] = useState([]);

  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [enrollNotice, setEnrollNotice] = useState('');

  const [detailsOpen, setDetailsOpen] = useState(false);
  const [selectedItem, setSelectedItem] = useState(null);
  const [detailsLoading, setDetailsLoading] = useState(false);
  const [detailsError, setDetailsError] = useState('');

  // Lekkie opóźnienie dla wpisywania tekstu (słowa kluczowe oraz lokalizacja)
  useEffect(() => {
    const timer = setTimeout(() => {
      setDebouncedKeyword(keyword);
    }, 250);
    return () => clearTimeout(timer);
  }, [keyword]);

  useEffect(() => {
    if (filterType !== FILTER_TYPES.LOCATION) {
      setDebouncedFilterValue(filterValue);
      return undefined;
    }
    const timer = setTimeout(() => {
      setDebouncedFilterValue(filterValue);
    }, 250);
    return () => clearTimeout(timer);
  }, [filterType, filterValue]);

  // Pobranie listy kategorii do filtra CATEGORY
  useEffect(() => {
    let cancelled = false;
    api
      .getCategories()
      .then((data) => {
        if (!cancelled && Array.isArray(data)) {
          setCategories(data);
        }
      })
      .catch(() => {});
    return () => {
      cancelled = true;
    };
  }, [api]);

  const activeFilter = useMemo(() => {
    const trimmedValue = debouncedFilterValue.trim();
    if (!filterType || !trimmedValue) return null;
    return { type: filterType, value: trimmedValue };
  }, [filterType, debouncedFilterValue]);

  const rememberCatalogMetadata = useCallback((catalogEvents) => {
    if (!Array.isArray(catalogEvents) || catalogEvents.length === 0) return;

    setOrganizerMap((prev) => {
      const next = new Map(prev);
      for (const item of catalogEvents) {
        const id = item?.organizer?.id;
        const name = item?.organizer?.displayName;
        if (id && name) {
          next.set(id, name);
        }
      }
      return next;
    });

    setKnownLocations((prev) => {
      const set = new Set(prev);
      for (const item of catalogEvents) {
        const loc = item?.event?.location?.trim();
        if (loc) set.add(loc);
      }
      return [...set].sort((a, b) => a.localeCompare(b, 'pl'));
    });
  }, []);

  const fetchCatalog = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await api.searchEvents({
        keyword: debouncedKeyword,
        filter: activeFilter,
        sortOrder
      });
      const list = Array.isArray(data) ? data : [];
      setItems(list);
      rememberCatalogMetadata(list);
    } catch (err) {
      setError(err.message || 'Nie udało się pobrać katalogu wydarzeń.');
    } finally {
      setLoading(false);
    }
  }, [api, debouncedKeyword, activeFilter, sortOrder, rememberCatalogMetadata]);

  useEffect(() => {
    let cancelled = false;
    setLoading(true);
    setError('');

    api
      .searchEvents({
        keyword: debouncedKeyword,
        filter: activeFilter,
        sortOrder
      })
      .then((data) => {
        if (cancelled) return;
        const list = Array.isArray(data) ? data : [];
        setItems(list);
        rememberCatalogMetadata(list);
      })
      .catch((err) => {
        if (cancelled) return;
        setError(err.message || 'Nie udało się pobrać katalogu wydarzeń.');
      })
      .finally(() => {
        if (!cancelled) setLoading(false);
      });

    return () => {
      cancelled = true;
    };
  }, [api, debouncedKeyword, activeFilter, sortOrder, rememberCatalogMetadata]);

  const organizers = useMemo(
    () =>
      [...organizerMap.entries()].sort(([, a], [, b]) =>
        a.localeCompare(b, 'pl')
      ),
    [organizerMap]
  );

  const handleFilterTypeChange = (nextType) => {
    setFilterType(nextType);
    setFilterValue('');
    setDebouncedFilterValue('');
  };

  const handleResetAll = () => {
    setKeyword('');
    setDebouncedKeyword('');
    setFilterType('');
    setFilterValue('');
    setDebouncedFilterValue('');
    setSortOrder(SORT_ORDERS.DATE_ASC);
  };

  const hasAnyCriteria =
    Boolean(keyword.trim()) ||
    Boolean(filterType) ||
    sortOrder !== SORT_ORDERS.DATE_ASC;

  const handleOpenDetails = async (eventId) => {
    setDetailsOpen(true);
    setSelectedItem(null);
    setDetailsError('');
    setDetailsLoading(true);

    try {
      const details = await api.getEventDetails(eventId);
      setSelectedItem(details);
    } catch (err) {
      setDetailsError(
        err.message || 'Nie udało się pobrać szczegółów wybranego wydarzenia.'
      );
    } finally {
      setDetailsLoading(false);
    }
  };

  const handleCloseDetails = () => {
    setDetailsOpen(false);
    setSelectedItem(null);
    setDetailsError('');
    setDetailsLoading(false);
  };

  const handleEnroll = (eventId, title) => {
    handleCloseDetails();
    if (typeof onNavigateToEnrollment === 'function') {
      onNavigateToEnrollment(eventId);
      return;
    }
    setEnrollNotice(
      `Wybrano zapis na wydarzenie „${title}” (eventId: ${eventId}). Zapisy realizuje Moduł 4.`
    );
  };

  const renderFilterValueControl = () => {
    switch (filterType) {
      case FILTER_TYPES.DATE:
        return (
          <input
            type="date"
            aria-label="Wartość filtra: data"
            value={filterValue}
            onChange={(e) => setFilterValue(e.target.value)}
          />
        );

      case FILTER_TYPES.CATEGORY:
        return (
          <select
            aria-label="Wartość filtra: kategoria"
            value={filterValue}
            onChange={(e) => setFilterValue(e.target.value)}
          >
            <option value="">Wybierz kategorię...</option>
            {categories.map((cat) => (
              <option key={cat.id} value={cat.id}>
                {cat.name}
              </option>
            ))}
          </select>
        );

      case FILTER_TYPES.ORGANIZER:
        return (
          <select
            aria-label="Wartość filtra: organizator"
            value={filterValue}
            onChange={(e) => setFilterValue(e.target.value)}
          >
            <option value="">Wybierz organizatora...</option>
            {organizers.map(([id, name]) => (
              <option key={id} value={id}>
                {name}
              </option>
            ))}
          </select>
        );

      case FILTER_TYPES.LOCATION:
        return (
          <>
            <input
              type="text"
              list="catalog-locations-list"
              aria-label="Wartość filtra: lokalizacja"
              placeholder="Wybierz lub wpisz dokładną lokalizację..."
              value={filterValue}
              onChange={(e) => setFilterValue(e.target.value)}
            />
            <datalist id="catalog-locations-list">
              {knownLocations.map((loc) => (
                <option key={loc} value={loc} />
              ))}
            </datalist>
          </>
        );

      case FILTER_TYPES.AVAILABILITY:
        return (
          <select
            aria-label="Wartość filtra: dostępność miejsc"
            value={filterValue}
            onChange={(e) => setFilterValue(e.target.value)}
          >
            <option value="">Wybierz dostępność...</option>
            <option value="AVAILABLE">Są wolne miejsca</option>
            <option value="FULL">Brak wolnych miejsc</option>
          </select>
        );

      default:
        return (
          <input
            type="text"
            disabled
            value=""
            placeholder="Najpierw wybierz typ filtra"
            aria-label="Wartość filtra (nieaktywne)"
          />
        );
    }
  };

  return (
    <>
      <div className="toolbar">
        <div>
          <h1 style={{ margin: 0 }}>Katalog wydarzeń</h1>
          <p className="subtitle">
            Przeglądaj i wyszukuj opublikowane wydarzenia edukacyjne oraz naukowe
          </p>
        </div>

        {hasAnyCriteria && (
          <button
            type="button"
            className="btn btn-secondary"
            onClick={handleResetAll}
          >
            Wyczyść kryteria
          </button>
        )}
      </div>

      {enrollNotice && (
        <div className="alert alert-success alert-row" role="status">
          <span>{enrollNotice}</span>
          <button
            type="button"
            className="btn btn-sm btn-secondary"
            onClick={() => setEnrollNotice('')}
          >
            Zamknij
          </button>
        </div>
      )}

      {error && (
        <div className="alert alert-error alert-row" role="alert">
          <span>{error}</span>
          <button
            type="button"
            className="btn btn-sm btn-secondary"
            onClick={fetchCatalog}
          >
            Odśwież
          </button>
        </div>
      )}

      <section
        className="event-card"
        style={{ marginBottom: '20px' }}
        aria-label="Wyszukiwanie, filtrowanie i sortowanie wydarzeń"
      >
        <div className="form-group">
          <label htmlFor="catalog-keyword">Szukaj po nazwie lub słowach kluczowych</label>
          <input
            id="catalog-keyword"
            type="search"
            placeholder="Wpisz nazwę wydarzenia lub słowa kluczowe (pusta fraza pokazuje wszystkie)..."
            value={keyword}
            onChange={(e) => setKeyword(e.target.value)}
          />
        </div>

        <div className="form-row form-row-3">
          <div className="form-group">
            <label htmlFor="catalog-filter-type">Filtruj według (maks. 1 filtr)</label>
            <select
              id="catalog-filter-type"
              value={filterType}
              onChange={(e) => handleFilterTypeChange(e.target.value)}
            >
              {FILTER_OPTIONS.map((opt) => (
                <option key={opt.value} value={opt.value}>
                  {opt.label}
                </option>
              ))}
            </select>
          </div>

          <div className="form-group">
            <label>Wartość filtra</label>
            {renderFilterValueControl()}
          </div>

          <div className="form-group">
            <label htmlFor="catalog-sort-order">Sortuj wyniki</label>
            <select
              id="catalog-sort-order"
              value={sortOrder}
              onChange={(e) => setSortOrder(e.target.value)}
            >
              {SORT_OPTIONS.map((opt) => (
                <option key={opt.value} value={opt.value}>
                  {opt.label}
                </option>
              ))}
            </select>
          </div>
        </div>
      </section>

      {loading ? (
        <div className="empty-state">Ładowanie katalogu wydarzeń...</div>
      ) : items.length === 0 ? (
        <div className="empty-state" role="status">
          <p style={{ margin: 0, fontWeight: 600, color: 'var(--text)' }}>
            Brak wydarzeń spełniających podane kryteria.
          </p>
          <p style={{ margin: 0 }}>
            Spróbuj zmienić wpisane słowa kluczowe lub wyczyścić wybrany filtr.
          </p>
          {hasAnyCriteria && (
            <button
              type="button"
              className="btn btn-primary"
              onClick={handleResetAll}
            >
              Pokaż wszystkie wydarzenia
            </button>
          )}
        </div>
      ) : (
        <div className="events-grid">
          {items.map(({ event, organizer, availableSeats }) => {
            const { date, time } = splitStartTime(event.startTime);
            const hasSeats = availableSeats > 0;

            return (
              <article key={event.id} className="event-card">
                <div className="event-card-header">
                  <span className="category-tag">
                    {event.categoryName || 'Bez kategorii'}
                  </span>
                  <span
                    className={`badge ${
                      hasSeats ? 'badge-published' : 'badge-archived'
                    }`}
                  >
                    {hasSeats
                      ? `Wolne miejsca: ${availableSeats}`
                      : 'Brak miejsc (0)'}
                  </span>
                </div>

                <h3 className="event-title">{event.title}</h3>

                <ul className="event-meta">
                  <li>
                    <strong>Termin:</strong> {date}, godz. {time}
                  </li>
                  <li>
                    <strong>Miejsce:</strong> {event.location || '—'}
                  </li>
                  <li>
                    <strong>Kategoria:</strong> {event.categoryName || 'Bez kategorii'}
                  </li>
                  <li>
                    <strong>Organizator:</strong>{' '}
                    {organizer?.displayName || 'Nieznany organizator'}
                  </li>
                  <li>
                    <strong>Liczba wolnych miejsc:</strong> {availableSeats}
                  </li>
                </ul>

                <div className="event-actions">
                  <button
                    type="button"
                    className="btn btn-sm btn-secondary"
                    onClick={() => handleOpenDetails(event.id)}
                  >
                    Szczegóły
                  </button>

                  {isAuthenticated && (
                    <button
                      type="button"
                      className="btn btn-sm btn-primary"
                      onClick={() => handleEnroll(event.id, event.title)}
                    >
                      Zapisz się
                    </button>
                  )}
                </div>
              </article>
            );
          })}
        </div>
      )}

      {detailsOpen && (
        <CatalogEventDetailsModal
          catalogEvent={selectedItem}
          loading={detailsLoading}
          error={detailsError}
          isAuthenticated={isAuthenticated}
          onClose={handleCloseDetails}
          onEnroll={handleEnroll}
        />
      )}
    </>
  );
}
