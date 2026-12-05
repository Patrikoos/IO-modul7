import React, { useMemo } from 'react';

function getStatusBadgeClass(status) {
    switch (status) {
        case 'DRAFT':
            return 'badge-draft';
        case 'ARCHIVED':
            return 'badge-archived';
        default:
            return 'badge-published';
    }
}

function getStatusLabel(status) {
    switch (status) {
        case 'DRAFT':
            return 'Szkic';
        case 'ARCHIVED':
            return 'Zarchiwizowane';
        default:
            return 'Opublikowane';
    }
}

export function ScheduleListView({ pozycje = [], onSelectPozycja }) {
    const groupedByDay = useMemo(() => {
        const groups = new Map();
        for (const pozycja of pozycje) {
            const start = new Date(pozycja.wydarzenie.dataRozpoczecia);
            const dateKey = start.toISOString().slice(0, 10);
            if (!groups.has(dateKey)) {
                groups.set(dateKey, {
                    dateKey,
                    label: start.toLocaleDateString('pl-PL', {
                        weekday: 'long',
                        day: 'numeric',
                        month: 'long',
                        year: 'numeric',
                    }),
                    items: [],
                });
            }
            groups.get(dateKey).items.push(pozycja);
        }
        return Array.from(groups.values());
    }, [pozycje]);

    if (pozycje.length === 0) {
        return (
            <div className="empty-state">
                Brak wydarzeń w harmonogramie dla wybranego zakresu dat.
            </div>
        );
    }

    return (
        <div className="schedule-days">
            {groupedByDay.map((group) => (
                <section key={group.dateKey} className="schedule-day-section" aria-labelledby={`day-${group.dateKey}`}>
                    <h2 id={`day-${group.dateKey}`} className="schedule-day-heading">
                        {group.label}
                    </h2>

                    <div className="events-grid">
                        {group.items.map((pozycja) => {
                            const { wydarzenie, czyZapisany, czyOrganizator, czyKonfliktTerminu, czyKonfliktMiejsca } = pozycja;
                            const start = new Date(wydarzenie.dataRozpoczecia);
                            const end = new Date(start.getTime() + (wydarzenie.czasTrwaniaMin || 60) * 60000);

                            const cardClasses = ['event-card'];
                            if (czyKonfliktMiejsca) cardClasses.push('schedule-card-conflict-place');
                            else if (czyKonfliktTerminu) cardClasses.push('schedule-card-conflict-time');

                            return (
                                <article key={wydarzenie.id} className={cardClasses.join(' ')}>
                                    <div className="schedule-card-badges">
                    <span className={`badge ${getStatusBadgeClass(wydarzenie.status)}`}>
                      {getStatusLabel(wydarzenie.status)}
                    </span>
                                        {czyOrganizator && <span className="category-tag">Organizator</span>}
                                        {czyZapisany && <span className="category-tag">Zapisany</span>}
                                        {czyKonfliktMiejsca && (
                                            <span className="cal-pill cal-pill-danger">Konflikt miejsca i terminu</span>
                                        )}
                                        {!czyKonfliktMiejsca && czyKonfliktTerminu && (
                                            <span className="cal-pill cal-pill-warn">Konflikt terminu</span>
                                        )}
                                    </div>

                                    <h3>{wydarzenie.tytul}</h3>

                                    <div className="event-meta">
                                        <div>
                                            Godzina:{' '}
                                            <strong>
                                                {start.toLocaleTimeString('pl-PL', { hour: '2-digit', minute: '2-digit' })}
                                                {' – '}
                                                {end.toLocaleTimeString('pl-PL', { hour: '2-digit', minute: '2-digit' })}
                                            </strong>{' '}
                                            ({wydarzenie.czasTrwaniaMin} min)
                                        </div>
                                        <div>
                                            Miejsce: <strong>{wydarzenie.lokalizacja || 'Nie określono'}</strong>
                                        </div>
                                    </div>

                                    <div className="action-group">
                                        <button
                                            type="button"
                                            className="btn btn-secondary btn-sm"
                                            onClick={() => onSelectPozycja && onSelectPozycja(pozycja)}
                                        >
                                            Szczegóły
                                        </button>
                                    </div>
                                </article>
                            );
                        })}
                    </div>
                </section>
            ))}
        </div>
    );
}