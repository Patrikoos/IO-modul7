import React, { useMemo } from 'react';
import FullCalendar from '@fullcalendar/react';
import classicThemePlugin from '@fullcalendar/react/themes/classic';
import dayGridPlugin from '@fullcalendar/react/daygrid';
import interactionPlugin from '@fullcalendar/react/interaction';
import plLocale from '@fullcalendar/react/locales/pl';

import '@fullcalendar/react/skeleton.css';
import '@fullcalendar/react/themes/classic/theme.css';
import '@fullcalendar/react/themes/classic/palette.css';
import '../../calendar.css';

const VIEW_MAP = {
    DZIENNY: 'dayGridDay',
    TYGODNIOWY: 'dayGridWeek',
    MIESIECZNY: 'dayGridMonth',
};

function formatLocalDate(date) {
    const y = date.getFullYear();
    const m = String(date.getMonth() + 1).padStart(2, '0');
    const d = String(date.getDate()).padStart(2, '0');
    return `${y}-${m}-${d}`;
}

export function EventCalendarView({
                                      pozycje = [],
                                      typWidoku = 'MIESIECZNY',
                                      dataOdniesienia,
                                      onSelectPozycja,
                                      onDateChange,
                                  }) {
    const events = useMemo(() => {
        return pozycje.map((pozycja) => {
            const { wydarzenie, czyZapisany, czyOrganizator, czyKonfliktTerminu, czyKonfliktMiejsca } = pozycja;
            const start = new Date(wydarzenie.dataRozpoczecia);
            const end = new Date(start.getTime() + (wydarzenie.czasTrwaniaMin || 60) * 60000);

            const classNames = ['fc-eduevent-item'];
            if (czyKonfliktMiejsca) classNames.push('fc-event-conflict-place');
            else if (czyKonfliktTerminu) classNames.push('fc-event-conflict-time');
            else if (czyOrganizator) classNames.push('fc-event-organizer');
            else if (czyZapisany) classNames.push('fc-event-registered');

            return {
                id: String(wydarzenie.id),
                title: wydarzenie.tytul,
                start,
                end,
                classNames,
                extendedProps: {
                    pozycja,
                    startLabel: start.toLocaleTimeString('pl-PL', { hour: '2-digit', minute: '2-digit' }),
                    endLabel: end.toLocaleTimeString('pl-PL', { hour: '2-digit', minute: '2-digit' }),
                },
            };
        });
    }, [pozycje]);

    return (
        <div className="calendar-surface">
            <FullCalendar
                plugins={[classicThemePlugin, dayGridPlugin, interactionPlugin]}
                locales={[plLocale]}
                locale="pl"
                eventDisplay="block"
                initialView={VIEW_MAP[typWidoku] || 'dayGridMonth'}
                initialDate={dataOdniesienia || undefined}
                key={typWidoku}
                headerToolbar={{
                    left: 'prev,next today',
                    center: 'title',
                    right: '',
                }}
                height="auto"
                events={events}
                datesSet={(arg) => {
                    if (onDateChange) {
                        const midDate = new Date((arg.start.getTime() + arg.end.getTime()) / 2);
                        onDateChange(formatLocalDate(midDate));
                    }
                }}
                eventClick={(info) => {
                    if (onSelectPozycja) {
                        onSelectPozycja(info.event.extendedProps.pozycja);
                    }
                }}
                eventContent={(arg) => {
                    const { pozycja: p, startLabel, endLabel } = arg.event.extendedProps;
                    const statusLabels = [
                        p.czyOrganizator ? 'Organizator' : null,
                        p.czyZapisany ? 'Zapisany' : null,
                        p.czyKonfliktMiejsca ? 'Konflikt miejsca' : p.czyKonfliktTerminu ? 'Konflikt terminu' : null,
                    ].filter(Boolean);

                    const tooltip = [`${startLabel}–${endLabel}`, arg.event.title, ...statusLabels].join(' • ');

                    return (
                        <div className="fc-eduevent-content" title={tooltip}>
                            <div className="fc-eduevent-title">
                <span className="fc-eduevent-time">
                  {startLabel}–{endLabel}
                </span>{' '}
                                <strong>{arg.event.title}</strong>
                            </div>
                            {statusLabels.length > 0 && (
                                <div className="fc-eduevent-badges">
                                    {p.czyOrganizator && <span className="cal-pill cal-pill-org">Organizator</span>}
                                    {p.czyZapisany && <span className="cal-pill cal-pill-reg">Zapisany</span>}
                                    {p.czyKonfliktMiejsca && <span className="cal-pill cal-pill-danger">Konflikt miejsca</span>}
                                    {!p.czyKonfliktMiejsca && p.czyKonfliktTerminu && (
                                        <span className="cal-pill cal-pill-warn">Konflikt terminu</span>
                                    )}
                                </div>
                            )}
                        </div>
                    );
                }}
            />
        </div>
    );
}