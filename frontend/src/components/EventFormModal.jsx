import React, { useEffect, useState } from 'react';
import { createNewEventForm } from './eventFormState.js';

function normalizeTimeForInput(timeValue) {
  if (!timeValue) return '12:00';
  return timeValue.slice(0, 5);
}

function normalizeTimeForApi(timeValue) {
  if (!timeValue) return '12:00:00';
  return timeValue.length === 5 ? `${timeValue}:00` : timeValue;
}

export default function EventFormModal({
  isOpen,
  initialEvent,
  categories,
  onClose,
  onSubmit
}) {
  const isEdit = Boolean(initialEvent);

  const [form, setForm] = useState(() => createNewEventForm());
  const [submitting, setSubmitting] = useState(false);
  const [errorMessage, setErrorMessage] = useState('');
  const [fieldErrors, setFieldErrors] = useState({});

  useEffect(() => {
    if (!isOpen) return;
    setErrorMessage('');
    setFieldErrors({});
    if (initialEvent) {
      setForm({
        title: initialEvent.title || '',
        description: initialEvent.description || '',
        date: initialEvent.date || createNewEventForm().date,
        time: normalizeTimeForInput(initialEvent.time),
        durationMinutes: initialEvent.durationMinutes ?? 60,
        location: initialEvent.location || '',
        speaker: initialEvent.speaker || '',
        capacity: initialEvent.capacity ?? 50,
        categoryId: initialEvent.category?.id || categories[0]?.id || '',
        publishImmediately: false
      });
    } else {
      setForm(createNewEventForm(categories));
    }
  }, [isOpen, initialEvent, categories]);

  if (!isOpen) return null;

  const handleChange = (e) => {
    const { name, value, type, checked } = e.target;
    setForm((prev) => ({
      ...prev,
      [name]: type === 'checkbox' ? checked : value
    }));
    if (fieldErrors[name]) {
      setFieldErrors((prev) => {
        const next = { ...prev };
        delete next[name];
        return next;
      });
    }
  };

  const handleSubmit = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    setErrorMessage('');
    setFieldErrors({});

    const payload = {
      title: form.title,
      description: form.description || null,
      date: form.date,
      time: normalizeTimeForApi(form.time),
      durationMinutes: Number(form.durationMinutes),
      location: form.location,
      speaker: form.speaker || null,
      capacity: Number(form.capacity),
      categoryId: form.categoryId
    };

    if (!isEdit) {
      payload.publishImmediately = Boolean(form.publishImmediately);
    }

    try {
      await onSubmit(payload);
    } catch (err) {
      setErrorMessage(err.message || 'Nie udało się zapisać wydarzenia.');
      if (err.fieldErrors) {
        setFieldErrors(err.fieldErrors);
      }
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="modal-backdrop" onClick={onClose}>
      <div className="modal" onClick={(e) => e.stopPropagation()}>
        <div className="modal-header">
          <h2>{isEdit ? 'Edytuj wydarzenie' : 'Nowe wydarzenie'}</h2>
          <button
            type="button"
            className="btn-icon"
            onClick={onClose}
            aria-label="Zamknij"
          >
            ✕
          </button>
        </div>

        <form onSubmit={handleSubmit} className="modal-body">
          {errorMessage && (
            <div className="alert alert-error">{errorMessage}</div>
          )}

          <div className="form-group">
            <label htmlFor="title">Tytuł wydarzenia *</label>
            <input
              id="title"
              name="title"
              type="text"
              required
              maxLength={255}
              value={form.title}
              onChange={handleChange}
              placeholder="np. Wykład otwarty: Architektura mikroserwisów"
            />
            {fieldErrors.title && (
              <span className="field-error">{fieldErrors.title}</span>
            )}
          </div>

          <div className="form-row">
            <div className="form-group">
              <label htmlFor="categoryId">Kategoria *</label>
              <select
                id="categoryId"
                name="categoryId"
                required
                value={form.categoryId}
                onChange={handleChange}
              >
                <option value="" disabled>
                  Wybierz kategorię
                </option>
                {categories.map((cat) => (
                  <option key={cat.id} value={cat.id}>
                    {cat.name}
                  </option>
                ))}
              </select>
              {fieldErrors.categoryId && (
                <span className="field-error">{fieldErrors.categoryId}</span>
              )}
            </div>

            <div className="form-group">
              <label htmlFor="speaker">Prowadzący</label>
              <input
                id="speaker"
                name="speaker"
                type="text"
                maxLength={255}
                value={form.speaker}
                onChange={handleChange}
                placeholder="np. dr inż. Jan Kowalski"
              />
              {fieldErrors.speaker && (
                <span className="field-error">{fieldErrors.speaker}</span>
              )}
            </div>
          </div>

          <div className="form-row form-row-3">
            <div className="form-group">
              <label htmlFor="date">Data *</label>
              <input
                id="date"
                name="date"
                type="date"
                required
                value={form.date}
                onChange={handleChange}
              />
              {fieldErrors.date && (
                <span className="field-error">{fieldErrors.date}</span>
              )}
            </div>

            <div className="form-group">
              <label htmlFor="time">Godzina *</label>
              <input
                id="time"
                name="time"
                type="time"
                required
                value={form.time}
                onChange={handleChange}
              />
              {fieldErrors.time && (
                <span className="field-error">{fieldErrors.time}</span>
              )}
            </div>

            <div className="form-group">
              <label htmlFor="durationMinutes">Czas trwania (min) *</label>
              <input
                id="durationMinutes"
                name="durationMinutes"
                type="number"
                min={1}
                required
                value={form.durationMinutes}
                onChange={handleChange}
              />
              {fieldErrors.durationMinutes && (
                <span className="field-error">
                  {fieldErrors.durationMinutes}
                </span>
              )}
            </div>
          </div>

          <div className="form-row">
            <div className="form-group">
              <label htmlFor="location">Lokalizacja *</label>
              <input
                id="location"
                name="location"
                type="text"
                required
                maxLength={255}
                value={form.location}
                onChange={handleChange}
                placeholder="np. Aula A1 / MS Teams"
              />
              {fieldErrors.location && (
                <span className="field-error">{fieldErrors.location}</span>
              )}
            </div>

            <div className="form-group">
              <label htmlFor="capacity">Limit miejsc *</label>
              <input
                id="capacity"
                name="capacity"
                type="number"
                min={1}
                required
                value={form.capacity}
                onChange={handleChange}
              />
              {fieldErrors.capacity && (
                <span className="field-error">{fieldErrors.capacity}</span>
              )}
            </div>
          </div>

          <div className="form-group">
            <label htmlFor="description">Opis wydarzenia</label>
            <textarea
              id="description"
              name="description"
              rows={4}
              value={form.description}
              onChange={handleChange}
              placeholder="Krótki opis programu, wymagań lub grupy docelowej..."
            />
          </div>

          {!isEdit && (
            <label className="checkbox-row">
              <input
                type="checkbox"
                name="publishImmediately"
                checked={form.publishImmediately}
                onChange={handleChange}
              />
              <span>Opublikuj wydarzenie od razu (odznacz, aby zapisać jako szkic)</span>
            </label>
          )}

          <div className="modal-footer">
            <button
              type="button"
              className="btn btn-secondary"
              onClick={onClose}
              disabled={submitting}
            >
              Anuluj
            </button>
            <button
              type="submit"
              className="btn btn-primary"
              disabled={submitting}
            >
              {submitting
                ? 'Zapisywanie...'
                : isEdit
                ? 'Zapisz zmiany'
                : 'Utwórz wydarzenie'}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
}
