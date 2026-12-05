import React, {useCallback, useEffect, useMemo, useState} from 'react';
import {createEventsApi} from '../api/eventsApi.js';
import {useAuth} from '../auth/AuthProvider.jsx';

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

    const isParticipant = status === 'authenticated' && profile?.role === 'PARTICIPANT';

    const loadRegistration = useCallback(async () => {
        if (!isParticipant) {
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
    }, [api, event.id, isParticipant]);

    useEffect(() => {
        loadRegistration();
    }, [loadRegistration]);

    if (event.status !== 'PUBLISHED') return null;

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
        if (registration && !window.confirm('Czy na pewno chcesz anulować zapis?')) return;

        setSaving(true);
        setError('');
        try {
            if (registration) {
                await api.cancelRegistration(event.id);
                setRegistration(null);
            } else {
                setRegistration(await api.registerForEvent(event.id));
            }
            await onChanged?.();
        } catch (err) {
            setError(err.message || 'Nie udało się zmienić statusu zapisu.');
            await loadRegistration();
        } finally {
            setSaving(false);
        }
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
            {error && <div className="alert alert-error" role="alert">{error}</div>}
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
        </div>
    );
}