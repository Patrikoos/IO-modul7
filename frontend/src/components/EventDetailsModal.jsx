import React, { useEffect, useRef } from 'react';
import StatusBadge from './StatusBadge.jsx';

export default function EventDetailsModal({
  event,
  readOnly = false,
  onClose,
  onEdit,
  onPublish,
  onArchive,
  onDelete
}) {
  const closeButton = useRef(null);
  const open = Boolean(event);
  useEffect(() => {
    if (!readOnly || !open) return undefined;
    const opener = document.activeElement;
    closeButton.current?.focus();
    return () => opener?.focus();
  }, [open, readOnly]);
  if (!event) return null;

  const isDraft = event.status === 'DRAFT';
  const isPublished = event.status === 'PUBLISHED';
  const isArchived = event.status === 'ARCHIVED';

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal" role="dialog" aria-modal="true" aria-label={event.title}
        onClick={(e) => e.stopPropagation()}
        onKeyDown={(e) => { if (e.key === 'Escape') onClose(); }}>
        <div className="modal-header">
          <div className="details-title-wrap">
            <h2>{event.title}</h2>
            <StatusBadge status={event.status} />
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
          <div className="details-grid">
            <div>
              <span className="detail-label">Kategoria</span>
              <p className="detail-value">{event.category?.name || '—'}</p>
            </div>
            <div>
              <span className="detail-label">Termin</span>
              <p className="detail-value">
                {event.date} o {event.time?.slice(0, 5)} ({event.durationMinutes}{' '}
                min)
              </p>
            </div>
            <div>
              <span className="detail-label">Lokalizacja</span>
              <p className="detail-value">{event.location}</p>
            </div>
            <div>
              <span className="detail-label">Prowadzący</span>
              <p className="detail-value">{event.speaker || 'Nie podano'}</p>
            </div>
            {event.organizerName && <div>
              <span className="detail-label">Organizator</span>
              <p className="detail-value">{event.organizerName}</p>
            </div>}
            <div>
              <span className="detail-label">Miejsca</span>
              <p className="detail-value">
                {event.registeredCount} / {event.capacity} zapisanych (wolnych:{' '}
                {event.availableSeats})
              </p>
            </div>
            <div>
              <span className="detail-label">ID wydarzenia</span>
              <p className="detail-value detail-mono">{event.id}</p>
            </div>
          </div>

          <div className="details-description">
            <span className="detail-label">Opis</span>
            <p>{event.description || 'Brak opisu wydarzenia.'}</p>
          </div>
        </div>

        <div className="modal-footer modal-footer-between">
          <div className="action-group">
            {!readOnly && isDraft && (
              <button
                type="button"
                className="btn btn-success"
                onClick={() => onPublish(event)}
              >
                Opublikuj
              </button>
            )}
            {!readOnly && isPublished && (
              <button
                type="button"
                className="btn btn-warning"
                onClick={() => onArchive(event)}
              >
                Archiwizuj
              </button>
            )}
            {!readOnly && !isArchived && (
              <>
                <button
                  type="button"
                  className="btn btn-secondary"
                  onClick={() => onEdit(event)}
                >
                  Edytuj
                </button>
                <button
                  type="button"
                  className="btn btn-danger"
                  onClick={() => onDelete(event)}
                >
                  Usuń
                </button>
              </>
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
