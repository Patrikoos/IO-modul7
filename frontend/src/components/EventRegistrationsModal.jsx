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
    const [promotionTarget, setPromotionTarget] = useState(null);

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

    const handlePromote = (registration) => {
        setError('');
        setFeedback('');
        setPromotionTarget(registration);
    };

    const closePromotionConfirmation = () => {
        if (promotingId !== null) return;
        setPromotionTarget(null);
    };

    const handleClose = () => {
        if (promotionTarget) {
            closePromotionConfirmation();
            return;
        }
        onClose();
    };

    const confirmPromotion = async () => {
        if (!promotionTarget || promotingId !== null || isFull) return;

        setPromotingId(promotionTarget.userId);
        setError('');
        setFeedback('');
        try {
            await api.promoteRegistration(event.id, promotionTarget.userId);
            setFeedback('Przesunięto na listę główną.');
            setPromotionTarget(null);
            onChanged?.();
        } catch (err) {
            setError(err.message || 'Nie udało się przesunąć uczestnika.');
        } finally {
            setPromotingId(null);
            await load();
        }
    };

    return (
        <Modal
            title={promotionTarget ? 'Potwierdź przesunięcie' : `Zapisy: ${event.title}`}
            onClose={handleClose}
        >
            <div className="modal-body">
                {error && <div className="alert alert-error" role="alert">{error}</div>}
                {feedback && <div className="alert alert-success" role="status">{feedback}</div>}
                {promotionTarget ? (
                    <p>
                        {isFull
                            ? `Brak wolnych miejsc (${confirmed.length}/${event.capacity}). `
                            + `Nie można przesunąć osoby ${personLabel(promotionTarget)} na listę główną.`
                            : `Przesunąć osobę ${personLabel(promotionTarget)} na listę główną?`}
                    </p>
                ) : (
                    <>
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
                                    {isFull && waitlist.length > 0 && (
                                        <p className="detail-value" role="status">
                                            Brak wolnych miejsc na liście głównej — nie można przesunąć uczestnika.
                                        </p>
                                    )}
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
                                                            disabled={promotingId !== null || isFull}
                                                            title={isFull ? 'Brak wolnych miejsc na liście głównej.' : undefined}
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
                    </>
                )}
            </div>
            <div className="modal-footer">
                {promotionTarget ? (
                    <>
                        <button
                            type="button"
                            className="btn btn-secondary"
                            onClick={closePromotionConfirmation}
                            disabled={promotingId !== null}
                        >
                            Anuluj
                        </button>
                        <button
                            type="button"
                            className="btn btn-primary"
                            onClick={confirmPromotion}
                            disabled={promotingId !== null || isFull}
                        >
                            {promotingId !== null ? 'Przesuwanie…' : 'Przesuń na listę główną'}
                        </button>
                    </>
                ) : (
                    <button type="button" className="btn btn-secondary" onClick={onClose}>
                        Zamknij
                    </button>
                )}
            </div>
        </Modal>
    );
}
