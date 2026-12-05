import React, {useCallback, useEffect, useMemo, useState} from 'react';
import {createEventsApi} from '../api/eventsApi.js';
import {useAuth} from '../auth/AuthProvider.jsx';
import Modal from './Modal.jsx';

const rowStyle = {
    display: 'flex',
    justifyContent: 'space-between',
    alignItems: 'center',
    gap: '12px',
    padding: '8px 0',
    borderBottom: '1px solid var(--border)'
};

const listStyle = {listStyle: 'none', margin: 0, padding: 0};

function Person({registration}) {
    return registration.userName
        ? <span title={registration.userId}>{registration.userName}</span>
        : <span className="detail-mono">{registration.userId}</span>;
}

function personLabel(registration) {
    return registration.userName || registration.userId;
}

export default function EventRegistrationsModal({event, onClose, onChanged}) {
    const {withSession} = useAuth();
    const api = useMemo(
        () => createEventsApi(undefined, undefined, undefined, withSession),
        [withSession]
    );
    const [lists, setLists] = useState(null);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState('');
    const [feedback, setFeedback] = useState('');
    const [promotingId, setPromotingId] = useState(null);

    const load = useCallback(async () => {
        try {
            setLists(await api.getEventRegistrations(event.id));
        } catch (err) {
            setError(err.message || 'Nie udało się pobrać listy zapisanych.');
        } finally {
            setLoading(false);
        }
    }, [api, event.id]);

    useEffect(() => {
        load();
    }, [load]);

    const confirmed = lists?.confirmedRegistrations ?? [];
    const waitlist = lists?.waitlistRegistrations ?? [];
    const cancelled = lists?.cancelledRegistrations ?? [];
    const isFull = confirmed.length >= event.capacity;
    const canPromote = event.status === 'PUBLISHED';

    const handlePromote = async (registration) => {
        const label = personLabel(registration);
        const message = isFull
            ? `Wydarzenie jest pełne (${confirmed.length}/${event.capacity}). `
            + `Przesunięcie osoby ${label} przekroczy limit miejsc. Kontynuować?`
            : `Przesunąć osobę ${label} na listę główną?`;
        if (!window.confirm(message)) return;

        setPromotingId(registration.userId);
        setError('');
        setFeedback('');
        try {
            await api.promoteRegistration(event.id, registration.userId);
            setFeedback('Przesunięto na listę główną.');
            onChanged?.();
        } catch (err) {
            setError(err.message || 'Nie udało się przesunąć uczestnika.');
        } finally {
            setPromotingId(null);
            await load();
        }
    };

    return (
        <Modal title={`Zapisy: ${event.title}`} onClose={onClose}>
            <div className="modal-body">
                {error && <div className="alert alert-error" role="alert">{error}</div>}
                {feedback && <div className="alert alert-success" role="status">{feedback}</div>}
                {loading && <p>Ładowanie zapisów…</p>}

                {lists && (
                    <>
                        <section>
                            <div className="detail-label">
                                Lista główna ({confirmed.length}/{event.capacity})
                            </div>
                            {confirmed.length > event.capacity && (
                                <div
                                    className="alert"
                                    role="status"
                                    style={{
                                        background: 'var(--warning-bg)',
                                        color: 'var(--warning)',
                                        border: '1px solid #fcd34d',
                                        marginTop: '8px',
                                        marginBottom: 0
                                    }}
                                >
                                    Liczba osób przekracza limit miejsc
                                    (ręczne przesunięcie z listy rezerwowej).
                                </div>
                            )}
                            {confirmed.length === 0 ? (
                                <p className="detail-value">Brak zapisanych osób.</p>
                            ) : (
                                <ul style={listStyle}>
                                    {confirmed.map((registration) => (
                                        <li key={registration.userId} style={rowStyle}>
                                            <Person registration={registration}/>
                                        </li>
                                    ))}
                                </ul>
                            )}
                        </section>

                        <section>
                            <div className="detail-label">
                                Lista rezerwowa ({waitlist.length})
                            </div>
                            {waitlist.length === 0 ? (
                                <p className="detail-value">Lista rezerwowa jest pusta.</p>
                            ) : (
                                <ol style={listStyle}>
                                    {waitlist.map((registration, index) => (
                                        <li key={registration.userId} style={rowStyle}>
                                            <span>
                                                {index + 1}. <Person registration={registration}/>
                                            </span>
                                            {canPromote && (
                                                <button
                                                    type="button"
                                                    className="btn btn-sm btn-primary"
                                                    onClick={() => handlePromote(registration)}
                                                    disabled={promotingId !== null}
                                                >
                                                    {promotingId === registration.userId
                                                        ? 'Przesuwanie…'
                                                        : 'Przesuń na listę główną'}
                                                </button>
                                            )}
                                        </li>
                                    ))}
                                </ol>
                            )}
                        </section>

                        {cancelled.length > 0 && (
                            <details>
                                <summary className="detail-label">
                                    Anulowane zapisy ({cancelled.length})
                                </summary>
                                <ul style={listStyle}>
                                    {cancelled.map((registration) => (
                                        <li key={registration.userId} style={rowStyle}>
                                            <Person registration={registration}/>
                                        </li>
                                    ))}
                                </ul>
                            </details>
                        )}
                    </>
                )}
            </div>
            <div className="modal-footer">
                <button type="button" className="btn btn-secondary" onClick={onClose}>
                    Zamknij
                </button>
            </div>
        </Modal>
    );
}
