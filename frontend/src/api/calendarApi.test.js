import test from 'node:test';
import assert from 'node:assert/strict';
import {
    buildCalendarQuery,
    buildScheduleQuery,
    fetchCalendar,
    fetchSchedule,
} from './calendarApi.js';

function createMockResponse(status, body) {
    return {
        ok: status >= 200 && status < 300,
        status,
        json: async () => body,
    };
}

test('buildCalendarQuery ustawia domyślny widok MIESIECZNY bez zbędnych parametrów', () => {
    const url = buildCalendarQuery();
    assert.equal(url, '/api/calendar?typWidoku=MIESIECZNY');
});

test('buildCalendarQuery poprawnie serializuje typWidoku, dataOdniesienia i tylkoMoje', () => {
    const url = buildCalendarQuery({
        typWidoku: 'TYGODNIOWY',
        dataOdniesienia: '2026-12-05',
        tylkoMoje: true,
    });
    assert.equal(url, '/api/calendar?typWidoku=TYGODNIOWY&dataOdniesienia=2026-12-05&tylkoMoje=true');
});

test('buildCalendarQuery pomija flagę tylkoMoje gdy ma wartość false', () => {
    const url = buildCalendarQuery({
        typWidoku: 'DZIENNY',
        dataOdniesienia: '2026-12-10',
        tylkoMoje: false,
    });
    assert.equal(url, '/api/calendar?typWidoku=DZIENNY&dataOdniesienia=2026-12-10');
});

test('buildScheduleQuery zwraca bazowy endpoint gdy brak zakresu dat', () => {
    assert.equal(buildScheduleQuery(), '/api/schedule');
    assert.equal(buildScheduleQuery({}), '/api/schedule');
});

test('buildScheduleQuery serializuje parametry dataOd i dataDo', () => {
    const url = buildScheduleQuery({
        dataOd: '2026-12-07',
        dataDo: '2026-12-13',
    });
    assert.equal(url, '/api/schedule?dataOd=2026-12-07&dataDo=2026-12-13');
});

test('fetchCalendar dla gościa (brak withSession) nie wysyła nagłówka Authorization', async (t) => {
    const payload = { typWidoku: 'MIESIECZNY', pozycje: [] };
    const fetchMock = t.mock.method(globalThis, 'fetch', async () => createMockResponse(200, payload));

    const result = await fetchCalendar({ typWidoku: 'MIESIECZNY' }, null);

    assert.deepEqual(result, payload);
    assert.equal(fetchMock.mock.callCount(), 1);

    const [calledUrl, calledInit] = fetchMock.mock.calls[0].arguments;
    assert.equal(calledUrl, '/api/calendar?typWidoku=MIESIECZNY');
    assert.equal(calledInit.headers.Accept, 'application/json');
    assert.equal(calledInit.headers.Authorization, undefined);
});

test('fetchCalendar dla zalogowanego użytkownika dołącza nagłówek Bearer z withSession', async (t) => {
    const payload = { typWidoku: 'TYGODNIOWY', tylkoMoje: true, pozycje: [{ czyZapisany: true }] };
    const fetchMock = t.mock.method(globalThis, 'fetch', async () => createMockResponse(200, payload));

    const fakeSessionId = '11111111-2222-3333-4444-555555555555';
    const withSession = async (fn) => fn(fakeSessionId);

    const result = await fetchCalendar(
        { typWidoku: 'TYGODNIOWY', dataOdniesienia: '2026-12-09', tylkoMoje: true },
        withSession
    );

    assert.deepEqual(result, payload);
    const [calledUrl, calledInit] = fetchMock.mock.calls[0].arguments;
    assert.equal(calledUrl, '/api/calendar?typWidoku=TYGODNIOWY&dataOdniesienia=2026-12-09&tylkoMoje=true');
    assert.equal(calledInit.headers.Authorization, `Bearer ${fakeSessionId}`);
});

test('fetchSchedule pobiera harmonogram z tokenem sesji', async (t) => {
    const payload = { liczbaKonfliktow: 1, pozycje: [] };
    const fetchMock = t.mock.method(globalThis, 'fetch', async () => createMockResponse(200, payload));

    const fakeSessionId = 'aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee';
    const withSession = async (fn) => fn(fakeSessionId);

    const result = await fetchSchedule({ dataOd: '2026-12-07', dataDo: '2026-12-13' }, withSession);

    assert.deepEqual(result, payload);
    const [calledUrl, calledInit] = fetchMock.mock.calls[0].arguments;
    assert.equal(calledUrl, '/api/schedule?dataOd=2026-12-07&dataDo=2026-12-13');
    assert.equal(calledInit.headers.Authorization, `Bearer ${fakeSessionId}`);
});

test('fetchSchedule rzuca błąd ze statusem 401 przy nieważnej sesji', async (t) => {
    t.mock.method(globalThis, 'fetch', async () => createMockResponse(401, { message: 'Unauthorized' }));

    const withSession = async (fn) => fn('wygasly-token');

    await assert.rejects(
        () => fetchSchedule({ dataOd: '2026-12-07', dataDo: '2026-12-13' }, withSession),
        (err) => err instanceof Error && err.status === 401
    );
});

test('fetchCalendar rzuca błąd ze statusem 500 przy awarii serwera', async (t) => {
    t.mock.method(globalThis, 'fetch', async () => createMockResponse(500, {}));

    await assert.rejects(
        () => fetchCalendar({ typWidoku: 'MIESIECZNY' }),
        (err) => err instanceof Error && err.status === 500
    );
});