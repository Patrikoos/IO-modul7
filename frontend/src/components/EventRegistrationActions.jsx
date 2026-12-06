import React, {useCallback, useEffect, useMemo, useState} from 'react';
import {createEventsApi} from '../api/eventsApi.js';
import {useAuth} from '../auth/AuthProvider.jsx';
import {isEventPast} from './eventRegistration.js';
import Modal from './Modal.jsx';

export default function RegistrationActions({event, onChanged}) {
    const {status, profile, withSession} = useAuth();
    const api = useMemo(
        () => createEventsApi(undefined, undefined, undefined, withSession),
        [withSession]
    );
    const [registration, setRegistration] = useState(null);
    const [loading, setLoading] = useState(true);
    const [saving, setSaving] = useState(false);
    const [error, setError] = useState('');
    const [cancelConfirmationOpen, setCancelConfirmationOpen] = useState(false);

    const isParticipant = status === 'authenticated' && profile?.role === 'PARTICIPANT';
    const isPastEvent = isEventPast(event.startTime, event.durationMinutes);

    const loadRegistration = useCallback(async () => {
        if (!isParticipant || isPastEvent) {
            setLoading(false);
            return;
        }

        setLoading(true);
        setError('');
        try {
            const currentRegistration = await api.getMyRegistration(event.id);
            setRegistration(
                !currentRegistration || currentRegistration.status === 'CANCELLED'
                    ? null
                    : currentRegistration
            );
        } catch (err) {
            if (err.status === 404) {
                setRegistration(null);
            } else {
                setError(err.message || 'Nie udało się sprawdzić zapisu na wydarzenie.');
            }
        } finally {
            setLoading(false);
        }
    }, [api, event.id, isParticipant, isPastEvent]);

    useEffect(() => {
        loadRegistration();
    }, [loadRegistration]);

    if (event.status !== 'PUBLISHED') return null;

    if (isPastEvent) {
        return (
            <div className="event-actions">
                <button type="button" className="btn btn-sm btn-secondary" disabled>
                    Wydarzenie już się zakończyło lub już trwa
                </button>
            </div>
        );
    }

    if (status === 'anonymous') {
        return (
            <div className="event-actions">
                <a className="btn btn-sm btn-primary" href="#/login">
                    Zaloguj się, aby się zapisać
                </a>
            </div>
        );
    }

    if (!isParticipant) return null;

    const handleRegistration = async () => {
        if (isEventPast(event.startTime, event.durationMinutes)) return;
        if (registration) {
            setError('');
            setCancelConfirmationOpen(true);
            return;
        }

        setSaving(true);
        setError('');
        try {
            setRegistration(await api.registerForEvent(event.id));
            await onChanged?.();
        } catch (err) {
            setError(err.message || 'Nie udało się zmienić statusu zapisu.');
            await loadRegistration();
        } finally {
            setSaving(false);
        }
    };

    const confirmCancellation = async () => {
        if (saving || !registration || isEventPast(event.startTime, event.durationMinutes)) return;

        setSaving(true);
        setError('');
        try {
            await api.cancelRegistration(event.id);
            setRegistration(null);
            setCancelConfirmationOpen(false);
            await onChanged?.();
        } catch (err) {
            setError(err.message || 'Nie udało się anulować zapisu.');
        } finally {
            setSaving(false);
        }
    };

    const closeCancelConfirmation = () => {
        if (saving) return;
        setCancelConfirmationOpen(false);
        setError('');
    };

    return (
        <div>
            {registration && (
                <p role="status">
                    {registration.status === 'WAITLIST'
                        ? `Jesteś na liście oczekujących${registration.waitlistPosition
                            ? ` — pozycja ${registration.waitlistPosition}`
                            : ''}.`
                        : registration.status === 'CONFIRMED'
                            ? 'Twój udział jest potwierdzony.'
                            : ''}
                </p>
            )}
            {error && !cancelConfirmationOpen && <div className="alert alert-error" role="alert">{error}</div>}
            <div className="event-actions">
                <button
                    type="button"
                    className={`btn btn-sm ${registration ? 'btn-danger' : 'btn-primary'}`}
                    onClick={handleRegistration}
                    disabled={loading || saving}
                >
                    {loading
                        ? 'Sprawdzanie zapisu…'
                        : saving
                            ? 'Zapisywanie…'
                            : registration
                                ? 'Anuluj zapis'
                                : 'Zapisz się'}
                </button>
            </div>
            {cancelConfirmationOpen && (
                <Modal title="Potwierdź wypisanie z wydarzenia" onClose={closeCancelConfirmation}>
                    <div className="modal-body">
                        <p>Czy na pewno chcesz anulować swój zapis na wydarzenie „{event.title}”?</p>
                        {error && <div className="alert alert-error" role="alert">{error}</div>}
                    </div>
                    <div className="modal-footer">
                        <button
                            type="button"
                            className="btn btn-secondary"
                            onClick={closeCancelConfirmation}
                            disabled={saving}
                        >
                            Pozostań zapisany
                        </button>
                        <button
                            type="button"
                            className="btn btn-danger"
                            onClick={confirmCancellation}
                            disabled={saving}
                        >
                            {saving ? 'Wypisywanie…' : 'Wypisz się'}
                        </button>
                    </div>
                </Modal>
            )}
        </div>
    );
}