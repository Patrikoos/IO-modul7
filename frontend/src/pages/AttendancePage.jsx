import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { QRCodeSVG } from 'qrcode.react';
import { createAttendanceApi } from '../api/attendanceApi.js';
import { createEventsApi } from '../api/eventsApi.js';
import { useAuth } from '../auth/AuthProvider.jsx';
import Modal from '../components/Modal.jsx';

const STATUS_LABELS = {
  OBECNY: 'Obecny',
  NIEOBECNY: 'Nieobecny',
  NIEOZNACZONA: 'Nieoznaczona'
};

function localDateTimeValue(date) {
  const local = new Date(date.getTime() - date.getTimezoneOffset() * 60000);
  return local.toISOString().slice(0, 16);
}

function formatDate(value) {
  if (!value) return 'Brak daty';
  const date = new Date(value);
  return Number.isNaN(date.getTime())
    ? 'Brak daty'
    : new Intl.DateTimeFormat('pl-PL', { dateStyle: 'medium', timeStyle: 'short' }).format(date);
}

function buildConfirmationUrl(token) {
  const configuredBase = import.meta.env?.VITE_PUBLIC_APP_URL;
  const appBase = configuredBase || `${window.location.origin}${window.location.pathname}`;
  return `${appBase.replace(/\/+$/, '')}/#/attendance?token=${encodeURIComponent(token)}`;
}

function clearConfirmationTokenFromUrl() {
  const hashPath = window.location.hash.split('?')[0];
  const cleanUrl = `${window.location.pathname}${window.location.search}${hashPath}`;
  window.history.replaceState(window.history.state, '', cleanUrl);
  window.dispatchEvent(new Event('hashchange'));
}

export default function AttendancePage({ confirmationToken = '' }) {
  const { withSession, profile } = useAuth();
  const canManageAttendance = profile?.role === 'ORGANIZER' || profile?.role === 'ADMIN';
  const attendanceApi = useMemo(() => createAttendanceApi(undefined, undefined, withSession), [withSession]);
  const eventsApi = useMemo(() => createEventsApi(undefined, undefined, undefined, withSession), [withSession]);

  const [history, setHistory] = useState([]);
  const [events, setEvents] = useState([]);
  const [selectedEventId, setSelectedEventId] = useState('');
  const [attendance, setAttendance] = useState([]);
  const [summary, setSummary] = useState(null);
  const [historyLoading, setHistoryLoading] = useState(true);
  const [eventsLoading, setEventsLoading] = useState(canManageAttendance);
  const [listLoading, setListLoading] = useState(false);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');
  const [confirming, setConfirming] = useState(false);
  const [confirmationRetry, setConfirmationRetry] = useState(0);
  const lastConfirmationAttempt = useRef('');
  const [savingParticipant, setSavingParticipant] = useState('');
  const [expiresAt, setExpiresAt] = useState(() => localDateTimeValue(new Date(Date.now() + 30 * 60 * 1000)));
  const [generatingQr, setGeneratingQr] = useState(false);
  const [qrCodes, setQrCodes] = useState([]);
  const [enlargedQr, setEnlargedQr] = useState(null);
  const [archivedQrWarningOpen, setArchivedQrWarningOpen] = useState(false);

  const loadHistory = useCallback(async () => {
    setHistoryLoading(true);
    setError('');
    try {
      setHistory(await attendanceApi.getOwnHistory() || []);
    } catch (err) {
      setError(err.message || 'Nie udało się pobrać historii obecności.');
    } finally {
      setHistoryLoading(false);
    }
  }, [attendanceApi]);

  useEffect(() => { loadHistory(); }, [loadHistory]);

  useEffect(() => {
    if (!canManageAttendance) {
      setEventsLoading(false);
      return;
    }
    let active = true;
    setEventsLoading(true);
    eventsApi.getMyEvents()
      .then((data) => {
        if (!active) return;
        const ownEvents = data || [];
        setEvents(ownEvents);
        setSelectedEventId((current) => current && ownEvents.some((event) => event.id === current)
          ? current : ownEvents[0]?.id || '');
      })
      .catch((err) => { if (active) setError(err.message || 'Nie udało się pobrać wydarzeń.'); })
      .finally(() => { if (active) setEventsLoading(false); });
    return () => { active = false; };
  }, [eventsApi, canManageAttendance]);

  const loadEventAttendance = useCallback(async () => {
    if (!selectedEventId || !canManageAttendance) {
      setAttendance([]);
      setSummary(null);
      return;
    }
    setListLoading(true);
    setError('');
    try {
      const [list, totals] = await Promise.all([
        attendanceApi.getAttendanceList(selectedEventId),
        attendanceApi.getSummary(selectedEventId)
      ]);
      setAttendance(list || []);
      setSummary(totals);
    } catch (err) {
      setError(err.message || 'Nie udało się pobrać danych frekwencji.');
    } finally {
      setListLoading(false);
    }
  }, [attendanceApi, selectedEventId, canManageAttendance]);

  useEffect(() => { loadEventAttendance(); }, [loadEventAttendance]);

  useEffect(() => {
    if (!confirmationToken) {
      lastConfirmationAttempt.current = '';
      return;
    }
    const attemptKey = `${confirmationToken}:${confirmationRetry}`;
    if (lastConfirmationAttempt.current === attemptKey) return;

    lastConfirmationAttempt.current = attemptKey;
    setConfirming(true);
    setError('');
    setFeedback('');
    attendanceApi.confirmAttendance(confirmationToken)
      .then(async () => {
        clearConfirmationTokenFromUrl();
        setFeedback('Obecność została potwierdzona.');
        await loadHistory();
      })
      .catch((err) => {
        // Zachowaj link po 401: zalogowanie w tej karcie uruchomi potwierdzenie ponownie.
        if (err.status !== 401 && err.status !== 0 && err.status < 500) {
          clearConfirmationTokenFromUrl();
        }
        setError(err.message || 'Nie udało się potwierdzić obecności.');
      })
      .finally(() => setConfirming(false));
  }, [attendanceApi, confirmationRetry, confirmationToken, loadHistory]);

  const selectedEvent = events.find((event) => event.id === selectedEventId);
  const isArchived = selectedEvent?.status === 'ARCHIVED';
  const sortedHistory = useMemo(() => [...history].sort((a, b) =>
    (b.eventDate || '').localeCompare(a.eventDate || '')), [history]);

  const markParticipant = async (participantId, status) => {
    setSavingParticipant(participantId);
    setError('');
    try {
      await attendanceApi.markAttendance(selectedEventId, participantId, status);
      setFeedback(`Zapisano status: ${STATUS_LABELS[status].toLowerCase()}.`);
      await loadEventAttendance();
    } catch (err) {
      setError(err.message || 'Nie udało się zapisać obecności.');
    } finally {
      setSavingParticipant('');
    }
  };

  const generateQr = async (event) => {
    event.preventDefault();
    if (isArchived) {
      setArchivedQrWarningOpen(true);
      return;
    }
    if (!expiresAt || !selectedEventId) return;
    setGeneratingQr(true);
    setError('');
    setFeedback('');
    try {
      const qr = await attendanceApi.generateQrCode(selectedEventId, `${expiresAt}:00`);
      setQrCodes((current) => [...current.filter((existingQr) => existingQr.eventID !== qr.eventID), qr]);
      setFeedback('Wygenerowano kod QR. Po zeskanowaniu otworzy się strona, która automatycznie potwierdzi obecność.');
    } catch (err) {
      setError(err.message || 'Nie udało się wygenerować kodu QR.');
    } finally {
      setGeneratingQr(false);
    }
  };

  return (
    <section className="attendance-page">
      <div className="toolbar attendance-heading">
        <div>
          <h1>Obecność i frekwencja</h1>
          <p className="subtitle">Potwierdzaj udział i sprawdzaj historię obecności na wydarzeniach.</p>
        </div>
      </div>

      {feedback && <div className="alert alert-success" role="status">{feedback}</div>}
      {confirming && <p className="attendance-muted" role="status">Potwierdzanie obecności ze zeskanowanego kodu...</p>}
      {error && <div className="alert alert-error alert-row" role="alert">
        <span>{error}</span>
        {confirmationToken ? (
          <button type="button" className="btn btn-sm btn-secondary" disabled={confirming}
            onClick={() => setConfirmationRetry((count) => count + 1)}>Ponów potwierdzenie</button>
        ) : (
          <button type="button" className="btn btn-sm btn-secondary" onClick={() => {
            loadHistory();
            if (canManageAttendance) loadEventAttendance();
          }}>Odśwież</button>
        )}
      </div>}

      <section className="attendance-panel" aria-labelledby="attendance-history-heading">
        <div className="attendance-section-heading">
          <div>
            <h2 id="attendance-history-heading">Moja historia obecności</h2>
            <p className="attendance-muted">Lista wydarzeń, na których zapisano Twój status.</p>
          </div>
          <button type="button" className="btn btn-secondary btn-sm" onClick={loadHistory} disabled={historyLoading}>
            {historyLoading ? 'Odświeżanie...' : 'Odśwież historię'}
          </button>
        </div>
        {historyLoading ? <p className="attendance-muted">Pobieranie historii...</p> : sortedHistory.length === 0 ? (
          <div className="empty-state attendance-empty">Brak zapisanych wpisów obecności.</div>
        ) : (
          <div className="attendance-history-list">
            {sortedHistory.map((entry) => <article className="attendance-history-item" key={`${entry.eventID}-${entry.status}`}>
              <div><h3>{entry.eventTitle || 'Nieznane wydarzenie'}</h3><span className="attendance-muted">{formatDate(entry.eventDate)}</span></div>
              <span className={`attendance-status attendance-status-${entry.status?.toLowerCase()}`}>{STATUS_LABELS[entry.status] || entry.status}</span>
            </article>)}
          </div>
        )}
      </section>

      {canManageAttendance && <section className="attendance-panel" aria-labelledby="manage-attendance-heading">
        <div className="attendance-section-heading">
          <div>
            <h2 id="manage-attendance-heading">Zarządzaj frekwencją</h2>
            <p className="attendance-muted">Lista obejmuje uczestników z potwierdzonym zapisem na wydarzenie.</p>
          </div>
          <button type="button" className="btn btn-secondary btn-sm" onClick={loadEventAttendance}
            disabled={listLoading || !selectedEventId}>{listLoading ? 'Odświeżanie...' : 'Odśwież listę'}</button>
        </div>

        {eventsLoading ? <p className="attendance-muted">Pobieranie wydarzeń...</p> : events.length === 0 ? (
          <div className="empty-state attendance-empty">Nie masz wydarzeń, dla których można zarządzać obecnością.</div>
        ) : <>
          <div className="attendance-event-picker">
            <div className="attendance-event-picker-heading">
              <h3>Wybierz wydarzenie</h3>
              <span className="attendance-muted">{events.length} {events.length === 1 ? 'wydarzenie' : 'wydarzeń'}</span>
            </div>
            <div className="attendance-event-list" role="group" aria-label="Wybierz wydarzenie do zarządzania obecnością">
              {events.map((event) => {
                const isSelected = event.id === selectedEventId;
                return <button
                  key={event.id}
                  type="button"
                  className={`attendance-event-option ${isSelected ? 'attendance-event-option-selected' : ''}`}
                  aria-pressed={isSelected}
                  onClick={() => setSelectedEventId(event.id)}
                >
                  <span className="attendance-event-date">
                    {formatDate(`${event.date || ''}T${event.time || '00:00'}`)}
                  </span>
                  <span className="attendance-event-details">
                    <span className="category-tag">{event.category?.name || 'Wydarzenie'}</span>
                    <strong className="attendance-event-title">{event.title}</strong>
                    <span className="attendance-event-location">{event.location || 'Miejsce niepodane'}</span>
                  </span>
                  <span className={`attendance-event-selection ${isSelected ? 'attendance-event-selection-active' : ''}`}>
                    {isSelected ? 'Wybrane' : 'Wybierz'}
                  </span>
                </button>;
              })}
            </div>
          </div>

          {summary?.participantsCount === 0 && <div className="empty-state attendance-empty">
            Brak danych o uczestnikach zapisanych na to wydarzenie.
          </div>}

          {summary && summary.participantsCount > 0 && <>
            <div className="stats-grid attendance-stats">
              <div className="stat-card"><span className="stat-label">Uczestnicy</span><strong className="stat-value">{summary.participantsCount}</strong></div>
              <div className="stat-card"><span className="stat-label">Obecni</span><strong className="stat-value stat-published">{summary.presentCount}</strong></div>
              <div className="stat-card"><span className="stat-label">Nieobecni</span><strong className="stat-value stat-archived">{summary.absentCount}</strong></div>
              <div className="stat-card"><span className="stat-label">Nieoznaczeni</span><strong className="stat-value">{summary.unmarkedCount}</strong></div>
              <div className="stat-card"><span className="stat-label">Frekwencja</span><strong className="stat-value">{summary.attendancePercentage == null ? '—' : `${Number(summary.attendancePercentage).toLocaleString('pl-PL', { maximumFractionDigits: 1 })}%`}</strong></div>
            </div>
            {summary.unmarkedCount > 0 && <p className="attendance-muted" role="status">
              Wynik jest niekompletny: część uczestników nie ma jeszcze oznaczonej obecności.
            </p>}
          </>}

          <form className="attendance-qr-form" onSubmit={generateQr}>
            <label className="form-group" htmlFor="qr-expires-at">
              Kod QR ważny do
              <input id="qr-expires-at" type="datetime-local" value={expiresAt} onChange={(event) => setExpiresAt(event.target.value)} required />
            </label>
            <button
              type="submit"
              className="btn btn-primary"
              disabled={generatingQr || !selectedEventId}
              onClick={(event) => {
                if (isArchived) {
                  event.preventDefault();
                  setArchivedQrWarningOpen(true);
                }
              }}
            >
              {generatingQr ? 'Generowanie...' : 'Wygeneruj kod QR'}
            </button>
          </form>

          {qrCodes.filter((qr) => qr.eventID === selectedEventId).map((qr) => <div className="attendance-qr-result" key={`${qr.eventID}-${qr.qrContent}`}>
            <button type="button" className="attendance-qr-trigger" onClick={() => setEnlargedQr(qr)}
              aria-label={`Powiększ kod QR dla wydarzenia ${selectedEvent?.title || ''}`} aria-haspopup="dialog">
              <QRCodeSVG value={buildConfirmationUrl(qr.qrContent)} size={320} level="M" title="Link QR do automatycznego potwierdzenia obecności" />
            </button>
            <div className="attendance-qr-info">
              <h3>Kod QR do potwierdzenia obecności</h3>
              <p className="attendance-muted">Ważny do {formatDate(qr.expiresAt)}. Po zeskanowaniu link otworzy EduEvent i automatycznie wyśle potwierdzenie. Jeśli uczestnik nie jest zalogowany, najpierw zobaczy logowanie.</p>
              <p className="attendance-muted">Kliknij kod QR, aby wyświetlić go powiększonego na środku ekranu.</p>
            </div>
          </div>)}

          <div className="attendance-table-wrap">
            {listLoading ? <p className="attendance-muted">Pobieranie listy obecności...</p> : attendance.length === 0 ? (
              <div className="empty-state attendance-empty">Brak uczestników z potwierdzonym zapisem na to wydarzenie.</div>
            ) : <table className="attendance-table">
              <thead><tr><th scope="col">Uczestnik</th><th scope="col">Status</th><th scope="col">Zmień status</th></tr></thead>
              <tbody>{attendance.map((participant) => <tr key={participant.participantId}>
                <td>{participant.displayName}</td>
                <td><span className={`attendance-status attendance-status-${participant.status?.toLowerCase()}`}>{STATUS_LABELS[participant.status] || participant.status}</span></td>
                <td><div className="action-group">
                  <button type="button" className="btn btn-success btn-sm" disabled={savingParticipant === participant.participantId || participant.status === 'OBECNY'}
                    onClick={() => markParticipant(participant.participantId, 'OBECNY')}>Obecny</button>
                  <button type="button" className="btn btn-warning btn-sm" disabled={savingParticipant === participant.participantId || participant.status === 'NIEOBECNY'}
                    onClick={() => markParticipant(participant.participantId, 'NIEOBECNY')}>Nieobecny</button>
                </div></td>
              </tr>)}</tbody>
            </table>}
          </div>
        </>}
      </section>}

      {enlargedQr && <Modal title="Kod QR do potwierdzenia obecności" onClose={() => setEnlargedQr(null)}>
        <div className="attendance-qr-preview">
          <QRCodeSVG value={buildConfirmationUrl(enlargedQr.qrContent)} size={520} level="M"
            title="Powiększony kod QR do potwierdzenia obecności" />
          <p className="attendance-muted">
            {selectedEvent?.title ? `${selectedEvent.title} · ` : ''}Ważny do {formatDate(enlargedQr.expiresAt)}
          </p>
        </div>
      </Modal>}
      {archivedQrWarningOpen && <Modal
        title="Nie można wygenerować kodu QR"
        onClose={() => setArchivedQrWarningOpen(false)}
      >
        <div className="modal-body">
          <p>Nie można generować kodu QR dla zarchiwizowanego wydarzenia.</p>
        </div>
        <div className="modal-footer">
          <button type="button" className="btn btn-primary" onClick={() => setArchivedQrWarningOpen(false)}>
            Rozumiem
          </button>
        </div>
      </Modal>}
    </section>
  );
}
