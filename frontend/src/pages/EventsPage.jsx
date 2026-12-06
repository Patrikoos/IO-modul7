import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { createEventsApi, eventsApi as publicApi } from '../api/eventsApi.js';
import { useAuth } from '../auth/AuthProvider.jsx';
import StatusBadge from '../components/StatusBadge.jsx';
import EventFormModal from '../components/EventFormModal.jsx';
import EventDetailsModal from '../components/EventDetailsModal.jsx';
import Modal from '../components/Modal.jsx';
import { filterCatalog } from './catalogFilters.js';
import RegistrationActions from '../components/EventRegistrationActions.jsx';
import EventRegistrationsModal from '../components/EventRegistrationsModal.jsx';

const STATUS_FILTERS = [
  { key: 'ALL', label: 'Wszystkie' },
  { key: 'DRAFT', label: 'Szkice' },
  { key: 'PUBLISHED', label: 'Opublikowane' },
  { key: 'ARCHIVED', label: 'Zarchiwizowane' }
];

const EMPTY_FILTERS = { from: '', to: '', category: '', organizer: '', availability: '', sort: 'date' };

export default function EventsPage({ publicCatalog = false }) {
  const { withSession, profile  } = useAuth();
  const eventsApi = useMemo(() => publicCatalog ? publicApi
    : createEventsApi(undefined, undefined, undefined, withSession), [publicCatalog, withSession]);
  const [events, setEvents] = useState([]);
  const [categories, setCategories] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');

  const [statusFilter, setStatusFilter] = useState('ALL');
  const [searchQuery, setSearchQuery] = useState('');
  const [filters, setFilters] = useState(EMPTY_FILTERS);
  const setFilter = (key, value) => setFilters((current) => ({ ...current, [key]: value }));

  const [formOpen, setFormOpen] = useState(false);
  const [editingEvent, setEditingEvent] = useState(null);
  const [selectedEvent, setSelectedEvent] = useState(null);
  const [deleteTarget, setDeleteTarget] = useState(null);
  const [deleteError, setDeleteError] = useState('');
  const [deleteSubmitting, setDeleteSubmitting] = useState(false);
  const [registrationsEvent, setRegistrationsEvent] = useState(null);

  const loadData = useCallback(async (showLoading = true) => {
    if (showLoading) setLoading(true);
    setError('');
    try {
      const [eventsData, categoriesData] = await Promise.all([
        publicCatalog ? eventsApi.getPublishedEvents() : eventsApi.getMyEvents(),
        eventsApi.getCategories()
      ]);
      setEvents(publicCatalog ? eventsData.map(({ event, organizerName }) => ({ ...event, organizerName }))
        : eventsData || []);
      setCategories(categoriesData || []);
    } catch (err) {
      setError(err.message || 'Nie udało się pobrać danych z backendu.');
    } finally {
      if (showLoading) setLoading(false);
    }
  }, [eventsApi, publicCatalog]);

  useEffect(() => {
    loadData();
    if (publicCatalog) return undefined;

    const refreshIfVisible = () => {
      if (document.visibilityState === 'visible') loadData(false);
    };
    const intervalId = window.setInterval(refreshIfVisible, 30000);
    window.addEventListener('focus', refreshIfVisible);

    return () => {
      window.clearInterval(intervalId);
      window.removeEventListener('focus', refreshIfVisible);
    };
  }, [loadData, publicCatalog]);

  const showFeedback = (msg) => {
    setFeedback(msg);
    setTimeout(() => setFeedback(''), 4000);
  };

  const stats = useMemo(() => {
    return {
      all: events.length,
      draft: events.filter((e) => e.status === 'DRAFT').length,
      published: events.filter((e) => e.status === 'PUBLISHED').length,
      archived: events.filter((e) => e.status === 'ARCHIVED').length
    };
  }, [events]);

  const filteredEvents = useMemo(() => {
    if (publicCatalog) return filterCatalog(events, searchQuery, filters);
    const q = searchQuery.trim().toLowerCase();
    return events.filter((ev) => {
      if (statusFilter !== 'ALL' && ev.status !== statusFilter) return false;
      if (!q) return true;
      return (
        ev.title?.toLowerCase().includes(q) ||
        ev.location?.toLowerCase().includes(q) ||
        ev.category?.name?.toLowerCase().includes(q) ||
        ev.speaker?.toLowerCase().includes(q)
      );
    });
  }, [events, statusFilter, searchQuery, publicCatalog, filters]);

  const organizers = useMemo(() => [...new Map(events.map((event) =>
    [event.organizerId, event.organizerName])).entries()]
    .filter(([, name]) => name)
    .sort(([, a], [, b]) => a.localeCompare(b, 'pl')), [events]);

  const handleOpenCreate = () => {
    setEditingEvent(null);
    setFormOpen(true);
  };

  const handleOpenEdit = (ev) => {
    setSelectedEvent(null);
    setEditingEvent(ev);
    setFormOpen(true);
  };

  const handleOpenDetails = async (ev) => {
    if (publicCatalog) {
      setSelectedEvent(ev);
      return;
    }
    try {
      const fresh = await eventsApi.getEventById(ev.id);
      setSelectedEvent(fresh);
    } catch (err) {
      setError(err.message);
    }
  };

  const handleFormSubmit = async (payload) => {
    if (editingEvent) {
      await eventsApi.updateEvent(editingEvent.id, payload);
      showFeedback('Zapisano zmiany wydarzenia.');
    } else {
      await eventsApi.createEvent(payload);
      showFeedback('Utworzono nowe wydarzenie.');
    }
    setFormOpen(false);
    setEditingEvent(null);
    await loadData();
  };

  const handlePublish = async (ev) => {
    setError('');
    try {
      const updated = await eventsApi.publishEvent(ev.id);
      showFeedback(`Wydarzenie "${updated.title}" zostało opublikowane.`);
      if (selectedEvent?.id === ev.id) setSelectedEvent(updated);
      await loadData();
    } catch (err) {
      setError(err.message);
    }
  };

  const handleArchive = async (ev) => {
    setError('');
    try {
      const updated = await eventsApi.archiveEvent(ev.id);
      showFeedback(`Wydarzenie "${updated.title}" zostało zarchiwizowane.`);
      if (selectedEvent?.id === ev.id) setSelectedEvent(updated);
      await loadData();
    } catch (err) {
      setError(err.message);
    }
  };

  const handleDelete = (ev) => {
    setDeleteError('');
    setDeleteTarget(ev);
  };

  const confirmDelete = async () => {
    if (!deleteTarget || deleteSubmitting) return;
    const eventToDelete = deleteTarget;
    setError('');
    setDeleteError('');
    setDeleteSubmitting(true);
    try {
      await eventsApi.deleteEvent(eventToDelete.id);
      showFeedback(`Usunięto wydarzenie "${eventToDelete.title}".`);
      if (selectedEvent?.id === eventToDelete.id) setSelectedEvent(null);
      setDeleteTarget(null);
      await loadData();
    } catch (err) {
      setDeleteError(err.message || 'Nie udało się usunąć wydarzenia.');
    } finally {
      setDeleteSubmitting(false);
    }
  };

  return (
    <>
      <div className="toolbar">
        <h1>{publicCatalog ? 'Wydarzenia' : 'Moje wydarzenia'}</h1>
        {!publicCatalog && <button type="button" className="btn btn-primary" onClick={handleOpenCreate}>
          + Nowe wydarzenie
        </button>}
      </div>
        {!publicCatalog && <section className="stats-grid">
          <div className="stat-card">
            <span className="stat-label">Wszystkie</span>
            <strong className="stat-value">{stats.all}</strong>
          </div>
          <div className="stat-card">
            <span className="stat-label">Szkice</span>
            <strong className="stat-value stat-draft">{stats.draft}</strong>
          </div>
          <div className="stat-card">
            <span className="stat-label">Opublikowane</span>
            <strong className="stat-value stat-published">
              {stats.published}
            </strong>
          </div>
          <div className="stat-card">
            <span className="stat-label">Zarchiwizowane</span>
            <strong className="stat-value stat-archived">
              {stats.archived}
            </strong>
          </div>
        </section>}

        {feedback && <div className="alert alert-success">{feedback}</div>}
        {error && (
          <div className="alert alert-error alert-row">
            <span>{error}</span>
            <button
              type="button"
              className="btn btn-sm btn-secondary"
              onClick={loadData}
            >
              Odśwież
            </button>
          </div>
        )}

        <section className="toolbar">
          {!publicCatalog && <div className="tabs">
            {STATUS_FILTERS.map((f) => (
              <button
                key={f.key}
                type="button"
                className={`tab ${statusFilter === f.key ? 'tab-active' : ''}`}
                onClick={() => setStatusFilter(f.key)}
              >
                {f.label}
              </button>
            ))}
          </div>}

          <input
            type="search"
            className="search-input"
            aria-label="Szukaj wydarzeń"
            placeholder="Szukaj po tytule, miejscu, kategorii..."
            value={searchQuery}
            onChange={(e) => setSearchQuery(e.target.value)}
          />
        </section>

        {publicCatalog && <section className="event-card" aria-label="Filtry wydarzeń">
          <div className="form-row-3">
            <label className="form-group">Data od
              <input type="date" value={filters.from} max={filters.to || undefined}
                onChange={(e) => setFilter('from', e.target.value)} />
            </label>
            <label className="form-group">Data do
              <input type="date" value={filters.to} min={filters.from || undefined}
                onChange={(e) => setFilter('to', e.target.value)} />
            </label>
            <label className="form-group">Kategoria
              <select value={filters.category} onChange={(e) => setFilter('category', e.target.value)}>
                <option value="">Wszystkie</option>
                {categories.map((category) => <option key={category.id} value={category.id}>{category.name}</option>)}
              </select>
            </label>
          </div>
          <div className="form-row-3">
            <label className="form-group">Organizator
              <select value={filters.organizer} onChange={(e) => setFilter('organizer', e.target.value)}>
                <option value="">Wszyscy</option>
                {organizers.map(([id, name]) => <option key={id} value={id}>{name}</option>)}
              </select>
            </label>
            <label className="form-group">Dostępność miejsc
              <select value={filters.availability} onChange={(e) => setFilter('availability', e.target.value)}>
                <option value="">Dowolna</option>
                <option value="available">Są wolne miejsca</option>
                <option value="full">Brak wolnych miejsc</option>
              </select>
            </label>
            <label className="form-group">Sortuj według
              <select value={filters.sort} onChange={(e) => setFilter('sort', e.target.value)}>
                <option value="date">Termin rosnąco</option>
                <option value="newest">Termin malejąco</option>
                <option value="title">Tytuł A–Z</option>
                <option value="seats">Najwięcej wolnych miejsc</option>
              </select>
            </label>
          </div>
        </section>}

        {loading ? (
          <div className="empty-state">Ładowanie wydarzeń...</div>
        ) : filteredEvents.length === 0 ? (
          <div className="empty-state">
            <p>Brak wydarzeń spełniających wybrane kryteria.</p>
            {!publicCatalog && <button
              type="button"
              className="btn btn-primary"
              onClick={handleOpenCreate}
            >
              Utwórz pierwsze wydarzenie
            </button>}
          </div>
        ) : (
          <div className="events-grid">
            {filteredEvents.map((ev) => {
              const isDraft = ev.status === 'DRAFT';
              const isPublished = ev.status === 'PUBLISHED';
              const isArchived = ev.status === 'ARCHIVED';
              const fillPercent =
                ev.capacity > 0
                  ? Math.min(
                      100,
                      Math.round((ev.registeredCount / ev.capacity) * 100)
                    )
                  : 0;

              return (
                <article key={ev.id} className="event-card">
                  <div className="event-card-header">
                    <span className="category-tag">
                      {ev.category?.name || 'Bez kategorii'}
                    </span>
                    <StatusBadge status={ev.status} />
                  </div>

                  <h3 className="event-title">{ev.title}</h3>

                  <ul className="event-meta">
                    <li>
                      <strong>Termin:</strong> {ev.date}, {ev.time?.slice(0, 5)}{' '}
                      ({ev.durationMinutes} min)
                    </li>
                    <li>
                      <strong>Miejsce:</strong> {ev.location}
                    </li>
                    {ev.speaker && (
                      <li>
                        <strong>Prowadzący:</strong> {ev.speaker}
                      </li>
                    )}
                    {publicCatalog && ev.organizerName && <li><strong>Organizator:</strong> {ev.organizerName}</li>}
                  </ul>

                  <div className="seats-box">
                    <div className="seats-row">
                      <span>Zapisani uczestnicy</span>
                      <span>
                        <strong>{ev.registeredCount}</strong> / {ev.capacity}
                      </span>
                    </div>
                    <div className="progress-track">
                      <div
                        className="progress-fill"
                        style={{ width: `${fillPercent}%` }}
                      />
                    </div>
                  </div>

                  <div className="event-actions">
                    <button
                      type="button"
                      className="btn btn-sm btn-secondary"
                      onClick={() => handleOpenDetails(ev)}
                    >
                      Szczegóły
                    </button>

                    {!publicCatalog && !isDraft && profile?.role === 'ORGANIZER' && (
                        <button
                            type="button"
                            className="btn btn-sm btn-secondary"
                            onClick={() => setRegistrationsEvent(ev)}
                        >
                            Zapisani
                        </button>
                    )}

                    {!publicCatalog && !isArchived && (
                      <button
                        type="button"
                        className="btn btn-sm btn-secondary"
                        onClick={() => handleOpenEdit(ev)}
                      >
                        Edytuj
                      </button>
                    )}

                    {!publicCatalog && isDraft && (
                      <button
                        type="button"
                        className="btn btn-sm btn-success"
                        onClick={() => handlePublish(ev)}
                      >
                        Opublikuj
                      </button>
                    )}

                    {!publicCatalog && isPublished && (
                      <button
                        type="button"
                        className="btn btn-sm btn-warning"
                        onClick={() => handleArchive(ev)}
                      >
                        Archiwizuj
                      </button>
                    )}

                    {!publicCatalog && !isArchived && (
                      <button
                        type="button"
                        className="btn btn-sm btn-danger"
                        onClick={() => handleDelete(ev)}
                      >
                        Usuń
                      </button>
                    )}
                  </div>
                  {publicCatalog && (
                      <RegistrationActions event={ev} onChanged={loadData} />
                  )}
                </article>
              );
            })}
          </div>
        )}

      {!publicCatalog && <EventFormModal
        isOpen={formOpen}
        initialEvent={editingEvent}
        categories={categories}
        onClose={() => {
          setFormOpen(false);
          setEditingEvent(null);
        }}
        onSubmit={handleFormSubmit}
      />}

      <EventDetailsModal
        event={selectedEvent}
        readOnly={publicCatalog}
        onClose={() => setSelectedEvent(null)}
        onEdit={handleOpenEdit}
        onPublish={handlePublish}
        onArchive={handleArchive}
        onDelete={handleDelete}
      />

      {deleteTarget && <Modal
        title="Potwierdź usunięcie wydarzenia"
        onClose={() => {
          if (!deleteSubmitting) {
            setDeleteTarget(null);
            setDeleteError('');
          }
        }}
      >
        <div className="modal-body">
          <p>Czy na pewno chcesz usunąć wydarzenie „{deleteTarget.title}”? Tej operacji nie można cofnąć.</p>
          {deleteError && <div className="alert alert-error" role="alert">{deleteError}</div>}
        </div>
        <div className="modal-footer">
          <button
            type="button"
            className="btn btn-secondary"
            onClick={() => setDeleteTarget(null)}
            disabled={deleteSubmitting}
          >
            Anuluj
          </button>
          <button
            type="button"
            className="btn btn-danger"
            onClick={confirmDelete}
            disabled={deleteSubmitting}
          >
            {deleteSubmitting ? 'Usuwanie…' : 'Usuń wydarzenie'}
          </button>
        </div>
      </Modal>}

      {registrationsEvent && (
          <EventRegistrationsModal
              event={registrationsEvent}
              onClose={() => setRegistrationsEvent(null)}
              onChanged={loadData}
          />
      )}
    </>
  );
}
