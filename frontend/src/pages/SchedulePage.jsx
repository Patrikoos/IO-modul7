import React, { useEffect, useMemo, useState } from 'react';
import { fetchSchedule } from '../api/calendarApi';
import { ScheduleListView } from '../components/calendar/ScheduleListView';
import { EventDetailsModal } from '../components/calendar/EventDetailsModal';
import { useAuth } from '../auth/AuthProvider.jsx';

function getCurrentWeekBounds() {
    const now = new Date();
    const day = now.getDay();
    const diffToMonday = day === 0 ? -6 : 1 - day;

    const monday = new Date(now);
    monday.setDate(now.getDate() + diffToMonday);

    const sunday = new Date(monday);
    sunday.setDate(monday.getDate() + 6);

    return {
        dataOd: monday.toISOString().slice(0, 10),
        dataDo: sunday.toISOString().slice(0, 10),
    };
}

export function SchedulePage({ user, onUnauthorized, onForbidden }) {
    const initialBounds = useMemo(() => getCurrentWeekBounds(), []);
    const [dataOd, setDataOd] = useState(initialBounds.dataOd);
    const [dataDo, setDataDo] = useState(initialBounds.dataDo);
    const [harmonogram, setHarmonogram] = useState(null);
    const [loading, setLoading] = useState(true);
    const [error, setError] = useState('');
    const [selectedPozycja, setSelectedPozycja] = useState(null);
    const auth = useAuth();
    const currentUser = user ?? auth.profile;

    useEffect(() => {
        if (!user) {
            setLoading(false);
            return;
        }

        let active = true;
        setLoading(true);
        setError('');

        fetchSchedule({ dataOd, dataDo }, auth.withSession)
            .then((data) => {
                if (active) setHarmonogram(data);
            })
            .catch((err) => {
                if (!active) return;
                if (err.status === 401 && onUnauthorized) {
                    onUnauthorized();
                    return;
                }
                if (err.status === 403 && onForbidden) {
                    onForbidden();
                    return;
                }
                setError('Nie udało się załadować harmonogramu wydarzeń.');
            })
            .finally(() => {
                if (active) setLoading(false);
            });

        return () => {
            active = false;
        };
    }, [user, dataOd, dataDo, onUnauthorized, onForbidden]);

    if (!user) {
        return (
            <main className="container main-content">
                <div className="empty-state">
                    <h2>Brak dostępu do harmonogramu</h2>
                    <p>Widok harmonogramu jest dostępny wyłącznie dla zalogowanych użytkowników.</p>
                    <a href="#/login" className="btn btn-primary">
                        Przejdź do logowania
                    </a>
                </div>
            </main>
        );
    }

    const pozycje = harmonogram?.pozycje || [];
    const liczbaKonfliktow = harmonogram?.liczbaKonfliktow || 0;
    const liczbaKonfliktowMiejsca = pozycje.filter((p) => p.czyKonfliktMiejsca).length;
    const canSeePlaceConflicts = user.role === 'ORGANIZER' || user.role === 'ADMIN';

    return (
        <div className="container main-content">
            <h1>Harmonogram</h1>
            <section className="stats-grid" aria-label="Podsumowanie harmonogramu">
                <div className="stat-card">
                    <div className="stat-label">Wydarzenia w zakresie</div>
                    <div className="stat-value">{pozycje.length}</div>
                </div>

                <div className="stat-card">
                    <div className="stat-label">Wykryte kolizje czasowe</div>
                    <div className="stat-value stat-value stat-warning">{liczbaKonfliktow}</div>
                </div>

                {canSeePlaceConflicts && (
                    <div className="stat-card">
                        <div className="stat-label">Wydarzenia z konfliktem miejsca</div>
                        <div className="stat-value stat-value stat-danger">{liczbaKonfliktowMiejsca}</div>
                    </div>
                )}
            </section>

            {liczbaKonfliktow > 0 && (
                <div className="alert alert-error" role="alert">
                    Uwaga: w wybranym przedziale czasowym wykryto nakładające się wydarzenia ({liczbaKonfliktow}).
                    Sprawdź oznaczone karty poniżej.
                </div>
            )}

            {error && (
                <div className="alert alert-error" role="alert">
                    {error}
                </div>
            )}

            <div className="toolbar">
                <div className="form-row">
                    <div className="form-group">
                        <label htmlFor="schedule-date-from">Data od</label>
                        <input
                            id="schedule-date-from"
                            type="date"
                            value={dataOd}
                            max={dataDo || undefined}
                            onChange={(e) => setDataOd(e.target.value)}
                        />
                    </div>

                    <div className="form-group">
                        <label htmlFor="schedule-date-to">Data do</label>
                        <input
                            id="schedule-date-to"
                            type="date"
                            value={dataDo}
                            min={dataOd || undefined}
                            onChange={(e) => setDataDo(e.target.value)}
                        />
                    </div>
                </div>

                <button
                    type="button"
                    className="btn btn-secondary"
                    onClick={() => {
                        const bounds = getCurrentWeekBounds();
                        setDataOd(bounds.dataOd);
                        setDataDo(bounds.dataDo);
                    }}
                >
                    Bieżący tydzień
                </button>
            </div>

            {loading && !harmonogram ? (
                <div className="empty-state">Ładowanie harmonogramu...</div>
            ) : (
                <ScheduleListView pozycje={pozycje} onSelectPozycja={setSelectedPozycja} />
            )}

            <EventDetailsModal pozycja={selectedPozycja} onClose={() => setSelectedPozycja(null)} />
        </div>
    );
}