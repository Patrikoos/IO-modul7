import React, { useMemo } from 'react';
import FullCalendar from '@fullcalendar/react';
import classicThemePlugin from '@fullcalendar/react/themes/classic';
import dayGridPlugin from '@fullcalendar/react/daygrid';
import timeGridPlugin from '@fullcalendar/react/timegrid';
import interactionPlugin from '@fullcalendar/react/interaction';
import plLocale from '@fullcalendar/react/locales/pl';

import '@fullcalendar/react/skeleton.css';
import '@fullcalendar/react/themes/classic/theme.css';
import '@fullcalendar/react/themes/classic/palette.css';

const VIEW_MAP = {
    DZIENNY: 'timeGridDay',
    TYGODNIOWY: 'timeGridWeek',
    MIESIECZNY: 'dayGridMonth',
};

export function EventCalendarView({ pozycje = [], typWidoku = 'MIESIECZNY', onSelectPozycja, onDateChange }) {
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
                extendedProps: { pozycja },
            };
        });
    }, [pozycje]);

    return (
        <div className="calendar-surface">
            <FullCalendar
                plugins={[classicThemePlugin, dayGridPlugin, timeGridPlugin, interactionPlugin]}
                locales={[plLocale]}
                locale="pl"
                eventDisplay="block"
                initialView={VIEW_MAP[typWidoku] || 'dayGridMonth'}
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
                        onDateChange(midDate.toISOString().slice(0, 10));
                    }
                }}
                eventClick={(info) => {
                    if (onSelectPozycja) {
                        onSelectPozycja(info.event.extendedProps.pozycja);
                    }
                }}
                eventContent={(arg) => {
                    const p = arg.event.extendedProps.pozycja;
                    return (
                        <div className="fc-eduevent-content">
                            <div className="fc-eduevent-title">
                                {arg.timeText && <span className="fc-eduevent-time">{arg.timeText} </span>}
                                <strong>{arg.event.title}</strong>
                            </div>
                            <div className="fc-eduevent-badges">
                                {p.czyOrganizator && <span className="cal-pill cal-pill-org">Organizator</span>}
                                {p.czyZapisany && <span className="cal-pill cal-pill-reg">Zapisany</span>}
                                {p.czyKonfliktMiejsca && <span className="cal-pill cal-pill-danger">Konflikt miejsca</span>}
                                {!p.czyKonfliktMiejsca && p.czyKonfliktTerminu && (
                                    <span className="cal-pill cal-pill-warn">Konflikt terminu</span>
                                )}
                            </div>
                        </div>
                    );
                }}
            />
        </div>
    );
}