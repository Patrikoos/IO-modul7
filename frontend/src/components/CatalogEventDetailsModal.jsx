import React, { useEffect, useRef } from 'react';
import StatusBadge from './StatusBadge.jsx';

export function splitStartTime(startTime) {
  if (!startTime || typeof startTime !== 'string') {
    return { date: '—', time: '—' };
  }
  const [datePart, timePart] = startTime.split('T');
  return {
    date: datePart || '—',
    time: timePart ? timePart.slice(0, 5) : '—'
  };
}

export default function CatalogEventDetailsModal({
  catalogEvent,
  loading = false,
  error = '',
  isAuthenticated = false,
  onClose,
  onEnroll
}) {
  const closeButton = useRef(null);
  const open = Boolean(catalogEvent || loading || error);

  useEffect(() => {
    if (!open) return undefined;
    const opener = document.activeElement;
    closeButton.current?.focus();
    return () => opener?.focus?.();
  }, [open]);

  if (!open) return null;

  const event = catalogEvent?.event;
  const organizerName = catalogEvent?.organizer?.displayName || 'Nieznany organizator';
  const availableSeats = catalogEvent?.availableSeats ?? 0;
  const { date, time } = splitStartTime(event?.startTime);

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div
        className="modal"
        role="dialog"
        aria-modal="true"
        aria-label={event?.title || 'Szczegóły wydarzenia'}
        onClick={(e) => e.stopPropagation()}
        onKeyDown={(e) => {
          if (e.key === 'Escape') onClose();
        }}
      >
        <div className="modal-header">
          <div className="details-title-wrap">
            <h2>{loading ? 'Ładowanie szczegółów...' : event?.title || 'Szczegóły wydarzenia'}</h2>
            {event?.status && <StatusBadge status={event.status} />}
          </div>
          <button
            type="button"
            ref={closeButton}
            className="btn-icon"
            onClick={onClose}
            aria-label="Zamknij"
          >
            ✕
          </button>
        </div>

        <div className="modal-body">
          {loading && (
            <div className="empty-state">Pobieranie szczegółów wydarzenia...</div>
          )}

          {!loading && error && (
            <div className="alert alert-error" role="alert">
              {error}
            </div>
          )}

          {!loading && !error && event && (
            <>
              <div className="details-grid">
                <div>
                  <span className="detail-label">Data</span>
                  <p className="detail-value">{date}</p>
                </div>
                <div>
                  <span className="detail-label">Godzina</span>
                  <p className="detail-value">{time}</p>
                </div>
                <div>
                  <span className="detail-label">Miejsce</span>
                  <p className="detail-value">{event.location || '—'}</p>
                </div>
                <div>
                  <span className="detail-label">Kategoria</span>
                  <p className="detail-value">{event.categoryName || 'Bez kategorii'}</p>
                </div>
                <div>
                  <span className="detail-label">Prowadzący</span>
                  <p className="detail-value">{event.speaker || 'Nie podano'}</p>
                </div>
                <div>
                  <span className="detail-label">Organizator</span>
                  <p className="detail-value">{organizerName}</p>
                </div>
                <div>
                  <span className="detail-label">Wolne miejsca</span>
                  <p className="detail-value">
                    {availableSeats > 0
                      ? `${availableSeats}`
                      : '0 (brak wolnych miejsc)'}
                  </p>
                </div>
                <div>
                  <span className="detail-label">Status</span>
                  <p className="detail-value">
                    {event.status === 'PUBLISHED' ? 'Opublikowane' : event.status}
                  </p>
                </div>
              </div>

              <div className="details-description">
                <span className="detail-label">Opis</span>
                <p>{event.description || 'Brak opisu wydarzenia.'}</p>
              </div>
            </>
          )}
        </div>

        <div className="modal-footer modal-footer-between">
          <div className="action-group">
            {!loading && !error && event && (
              isAuthenticated ? (
                <button
                  type="button"
                  className="btn btn-primary"
                  onClick={() => onEnroll?.(event.id, event.title)}
                >
                  Przejdź do zapisu
                </button>
              ) : (
                <a className="btn btn-primary" href="#/login" onClick={onClose}>
                  Zaloguj się, aby się zapisać
                </a>
              )
            )}
          </div>

          <button type="button" className="btn btn-secondary" onClick={onClose}>
            Zamknij
          </button>
        </div>
      </div>
    </div>
  );
}
