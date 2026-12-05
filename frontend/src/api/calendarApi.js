export function buildCalendarQuery({ typWidoku = 'MIESIECZNY', dataOdniesienia, tylkoMoje = false } = {}) {
    const params = new URLSearchParams();
    params.set('typWidoku', typWidoku);
    if (dataOdniesienia) {
        params.set('dataOdniesienia', dataOdniesienia);
    }
    if (tylkoMoje) {
        params.set('tylkoMoje', 'true');
    }
    return `/api/calendar?${params.toString()}`;
}

export function buildScheduleQuery({ dataOd, dataDo } = {}) {
    const params = new URLSearchParams();
    if (dataOd) params.set('dataOd', dataOd);
    if (dataDo) params.set('dataDo', dataDo);
    const qs = params.toString();
    return qs ? `/api/schedule?${qs}` : '/api/schedule';
}

function getAuthHeaders() {
    const sessionId = sessionStorage.getItem('sessionId');
    return sessionId ? { Authorization: `Bearer ${sessionId}` } : {};
}

export async function fetchCalendar(params, fetchImpl = fetch) {
    const response = await fetchImpl(buildCalendarQuery(params), {
        headers: {
            Accept: 'application/json',
            ...getAuthHeaders(),
        },
    });

    if (!response.ok) {
        const error = new Error(`Błąd pobierania kalendarza (${response.status})`);
        error.status = response.status;
        throw error;
    }
    return response.json();
}

export async function fetchSchedule(params, fetchImpl = fetch) {
    const response = await fetchImpl(buildScheduleQuery(params), {
        headers: {
            Accept: 'application/json',
            ...getAuthHeaders(),
        },
    });

    if (!response.ok) {
        const error = new Error(`Błąd pobierania harmonogramu (${response.status})`);
        error.status = response.status;
        throw error;
    }
    return response.json();
}