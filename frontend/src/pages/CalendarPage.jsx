import React, { useEffect, useState } from 'react';
import { fetchCalendar } from '../api/calendarApi';
import { EventCalendarView } from '../components/calendar/EventCalendarView';
import { EventDetailsModal } from '../components/calendar/EventDetailsModal';

import { useAuth } from '../auth/AuthProvider.jsx';

const TABS = [
    { id: 'DZIENNY', label: 'Dzienny' },
    { id: 'TYGODNIOWY', label: 'Tygodniowy' },
    { id: 'MIESIECZNY', label: 'Miesięczny' },
];

export function CalendarPage({ user, onUnauthorized }) {
    const auth = useAuth();
    const currentUser = user ?? auth.profile;
    const sessionRunner = auth.status === 'authenticated' ? auth.withSession : null;

    const [typWidoku, setTypWidoku] = useState('MIESIECZNY');
    const [dataOdniesienia, setDataOdniesienia] = useState(() => new Date().toISOString().slice(0, 10));
    const [tylkoMoje, setTylkoMoje] = useState(false);
    const [widok, setWidok] = useState(null);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState('');
    const [selectedPozycja, setSelectedPozycja] = useState(null);

    const canFilterMine = user && (user.role === 'PARTICIPANT' || user.role === 'ORGANIZER');

    useEffect(() => {
        let active = true;
        setLoading(true);
        setError('');

        fetchCalendar({ typWidoku, dataOdniesienia, tylkoMoje: canFilterMine && tylkoMoje }, sessionRunner)
            .then((data) => {
                if (active) setWidok(data);
            })
            .catch((err) => {
                if (!active) return;
                if (err.status === 401 && onUnauthorized) {
                    onUnauthorized();
                    return;
                }
                setError('Nie udało się załadować widoku kalendarza.');
            })
            .finally(() => {
                if (active) setLoading(false);
            });

        return () => {
            active = false;
        };
    }, [typWidoku, dataOdniesienia, tylkoMoje, canFilterMine, onUnauthorized]);

    return (
        <div className="container main-content">
            <h1>Kalendarz</h1>
            <div className="toolbar">
                <div className="tabs" role="tablist" aria-label="Tryb widoku kalendarza">
                    {TABS.map((tab) => (
                        <button
                            key={tab.id}
                            type="button"
                            role="tab"
                            aria-selected={typWidoku === tab.id}
                            className={`tab ${typWidoku === tab.id ? 'tab-active' : ''}`}
                            onClick={() => setTypWidoku(tab.id)}
                        >
                            {tab.label}
                        </button>
                    ))}
                </div>

                {canFilterMine && (
                    <label className="checkbox-row">
                        <input
                            type="checkbox"
                            checked={tylkoMoje}
                            onChange={(e) => setTylkoMoje(e.target.checked)}
                        />
                        <span>{user.role === 'ORGANIZER' ? 'Tylko organizowane przeze mnie' : 'Tylko moje zapisane'}</span>
                    </label>
                )}
            </div>

            {error && (
                <div className="alert alert-error" role="alert">
                    {error}
                </div>
            )}

            {loading && !widok ? (
                <div className="empty-state">Ładowanie kalendarza wydarzeń...</div>
            ) : (
                <EventCalendarView
                    pozycje={widok?.pozycje || []}
                    typWidoku={typWidoku}
                    onSelectPozycja={setSelectedPozycja}
                    onDateChange={setDataOdniesienia}
                    dataOdniesienia={dataOdniesienia}
                />
            )}

            <EventDetailsModal pozycja={selectedPozycja} onClose={() => setSelectedPozycja(null)} />
        </div>
    );
}