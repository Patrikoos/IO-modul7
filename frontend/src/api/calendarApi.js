export function buildCalendarQuery({ typWidoku = 'MIESIECZNY', dataOdniesienia, tylkoMoje = false } = {}) {
    const params = new URLSearchParams();
    params.set('typWidoku', typWidoku);
    if (dataOdniesienia) params.set('dataOdniesienia', dataOdniesienia);
    if (tylkoMoje) params.set('tylkoMoje', 'true');
    return `/api/calendar?${params.toString()}`;
}

export function buildScheduleQuery({ dataOd, dataDo } = {}) {
    const params = new URLSearchParams();
    if (dataOd) params.set('dataOd', dataOd);
    if (dataDo) params.set('dataDo', dataDo);
    const qs = params.toString();
    return qs ? `/api/schedule?${qs}` : '/api/schedule';
}

async function requestWithOptionalSession(url, withSession) {
    const fetcher = withSession
        ? (targetUrl, init) => withSession((sessionId) => fetch(targetUrl, {
            ...init,
            headers: {
                ...init?.headers,
                Authorization: `Bearer ${sessionId}`,
            },
        }))
        : fetch;

    const response = await fetcher(url, {
        headers: { Accept: 'application/json' },
    });

    if (!response.ok) {
        const error = new Error(`Błąd żądania (${response.status})`);
        error.status = response.status;
        throw error;
    }
    return response.json();
}

export function fetchCalendar(params, withSession) {
    return requestWithOptionalSession(buildCalendarQuery(params), withSession);
}

export function fetchSchedule(params, withSession) {
    return requestWithOptionalSession(buildScheduleQuery(params), withSession);
}