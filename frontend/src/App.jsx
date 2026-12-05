import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { createNotificationsApi } from './api/notificationsApi.js';
import { AuthProvider, useAuth } from './auth/AuthProvider.jsx';
import { navigate, useHashRoute } from './auth/navigation.js';
import RoleBadge from './components/RoleBadge.jsx';
import AdminPage from './pages/AdminPage.jsx';
import AttendancePage from './pages/AttendancePage.jsx';
import EventsPage from './pages/EventsPage.jsx';
import LoginPage from './pages/LoginPage.jsx';
import NotificationsPage from './pages/NotificationsPage.jsx';
import ProfilePage from './pages/ProfilePage.jsx';
import RegisterPage from './pages/RegisterPage.jsx';
import { CalendarPage } from './pages/CalendarPage.jsx';
import { SchedulePage } from './pages/SchedulePage.jsx';
import './calendar.css';


export default function App() {
  return (
    <AuthProvider>
      <Shell />
    </AuthProvider>
  );
}

function Shell() {
  const auth = useAuth();
  const routeLocation = useHashRoute();
  const queryIndex = routeLocation.indexOf('?');
  const route = queryIndex < 0 ? routeLocation : routeLocation.slice(0, queryIndex);
  const routeQuery = queryIndex < 0 ? '' : routeLocation.slice(queryIndex + 1);
  const attendanceToken = new URLSearchParams(routeQuery).get('token') || '';
  const [logoutError, setLogoutError] = useState('');
  const [loggingOut, setLoggingOut] = useState(false);
  const [unreadNotifications, setUnreadNotifications] = useState(0);
  const { withSession } = auth;
  const notificationsApi = useMemo(() => createNotificationsApi(undefined, undefined, withSession), [withSession]);
  const handleUnreadCountChange = useCallback((count) => setUnreadNotifications(count), []);

  const handleLogout = async () => {
    setLoggingOut(true);
    setLogoutError('');
    try {
      await auth.signOut();
      navigate('');
    } catch (err) {
      setLogoutError(
        `Nie udało się potwierdzić wylogowania na serwerze — sesja może być nadal aktywna. ${err.message}`
      );
    } finally {
      setLoggingOut(false);
    }
  };

  const handleRegistered = (profile) => {
    auth.setNotice({
      type: 'success',
      text: `Utworzono konto „${profile.login}”. Zaloguj się, aby kontynuować.`,
      login: profile.login
    });
    navigate('login');
  };

  const isAdmin = auth.profile?.role === 'ADMIN';
  const canManageEvents = isAdmin || auth.profile?.role === 'ORGANIZER';
  const isCatalog = route === 'catalog' || (route === 'events' && !canManageEvents);
  const isProfile =
      !isCatalog &&
      !['admin', 'events', 'attendance', 'notifications', 'calendar', 'schedule'].includes(route);

  // Po zalogowaniu ekrany gościa nie mają sensu: adres przechodzi na profil.
  const onGuestRoute = ['', 'login', 'register'].includes(route);
  useEffect(() => {
    if (auth.status === 'authenticated' && onGuestRoute) navigate('profile');
  }, [auth.status, onGuestRoute]);

  // Przed wejściem do widoku zależnego od roli pobieramy aktualną rolę z serwera.
  const { status, refreshProfile } = auth;
  useEffect(() => {
    if (status === 'authenticated' && ['admin', 'events', 'attendance'].includes(route)) {
      refreshProfile().catch(() => {});
    }
  }, [status, route, refreshProfile]);

  // Licznik nieprzeczytanych powiadomień (Moduł 7) odświeżany przy zmianie widoku.
  useEffect(() => {
    if (status !== 'authenticated') {
      setUnreadNotifications(0);
      return;
    }
    notificationsApi.getUnreadCount()
      .then((data) => setUnreadNotifications(data?.count ?? 0))
      .catch(() => {});
  }, [status, route, notificationsApi]);

  return (
    <div className="app-shell">
      <header className="topbar">
        <div className="container topbar-inner">
          <div>
            <div className="brand-row">
              {auth.status === 'anonymous'
                ? <a className="brand-logo" href="#/">EduEvent</a>
                : <span className="brand-logo">EduEvent</span>}
            </div>
          </div>

          {auth.status === 'anonymous' && !['login', 'register', 'attendance', 'notifications'].includes(route) && (
            <div className="action-group">
              <a className="btn btn-secondary" href="#/calendar">Kalendarz wydarzeń</a>
              {!['login', 'register', 'attendance', 'notifications'].includes(route) && (
                  <a className="btn btn-primary" href="#/login">Zaloguj się / Zarejestruj się</a>
              )}
            </div>
          )}
          {auth.status === 'authenticated' && (
            <div className="user-box">
              <div className="user-chip">
                <span className="user-name">
                  {auth.profile.firstName} {auth.profile.lastName}
                </span>
                <RoleBadge role={auth.profile.role} />
              </div>
              <button
                type="button"
                className="btn btn-secondary"
                onClick={handleLogout}
                disabled={loggingOut}
              >
                {loggingOut ? 'Wylogowywanie...' : 'Wyloguj'}
              </button>
            </div>
          )}
        </div>
      </header>

      <main className="container main-content">
        {auth.status === 'checking' && (
          <div className="empty-state">Sprawdzanie sesji...</div>
        )}

        {auth.status === 'error' && (
          <div className="empty-state">
            <p>Nie udało się sprawdzić sesji. {auth.error}</p>
            <div className="action-group">
              <button type="button" className="btn btn-primary" onClick={auth.restore}>
                Spróbuj ponownie
              </button>
              <button
                type="button"
                className="btn btn-secondary"
                onClick={() => auth.endSession()}
              >
                Zaloguj się ponownie
              </button>
            </div>
          </div>
        )}

        {auth.status === 'anonymous' &&
          (route === 'register' ? (
            <RegisterPage onRegistered={handleRegistered} />
          ) : route === 'login' ? (
            <LoginPage />
          ): route === 'calendar' ? (
              <CalendarPage user={null} />
          ) : route === 'schedule' ? (
              <SchedulePage user={null} />
          ) : route === 'attendance' ? (
            <LoginPage description={attendanceToken
              ? 'Zaloguj się, aby potwierdzić obecność zeskanowanym kodem. Potwierdzenie wyśle się automatycznie po zalogowaniu.'
              : 'Zaloguj się, aby zobaczyć swoją historię obecności.'} />
          ) : route === 'notifications' ? (
            <LoginPage description="Zaloguj się, aby zobaczyć swoje powiadomienia." />
          ) : (
            <EventsPage publicCatalog />
          ))}

        {auth.status === 'authenticated' && (
          <>
            {logoutError && (
              <div className="alert alert-error alert-row" role="alert">
                <span>{logoutError}</span>
                <button
                  type="button"
                  className="btn btn-sm btn-secondary"
                  onClick={handleLogout}
                  disabled={loggingOut}
                >
                  Ponów wylogowanie
                </button>
              </div>
            )}

            <nav className="toolbar" aria-label="Widoki konta">
              <div className="tabs">
                <a
                  href="#/profile"
                  className={`tab ${isProfile ? 'tab-active' : ''}`}
                  aria-current={isProfile ? 'page' : undefined}
                >
                  Mój profil
                </a>
                <a
                    href="#/calendar"
                    className={`tab ${route === 'calendar' ? 'tab-active' : ''}`}
                    aria-current={route === 'calendar' ? 'page' : undefined}
                >
                  Kalendarz
                </a>
                <a
                    href="#/schedule"
                    className={`tab ${route === 'schedule' ? 'tab-active' : ''}`}
                    aria-current={route === 'schedule' ? 'page' : undefined}
                >
                  Harmonogram
                </a>
                <a
                  href="#/catalog"
                  className={`tab ${isCatalog ? 'tab-active' : ''}`}
                  aria-current={isCatalog ? 'page' : undefined}
                >
                  Wydarzenia
                </a>
                <a
                  href="#/attendance"
                  className={`tab ${route === 'attendance' ? 'tab-active' : ''}`}
                  aria-current={route === 'attendance' ? 'page' : undefined}
                >
                  Obecność
                </a>
                <a
                  href="#/notifications"
                  className={`tab ${route === 'notifications' ? 'tab-active' : ''}`}
                  aria-current={route === 'notifications' ? 'page' : undefined}
                >
                  Powiadomienia
                  {unreadNotifications > 0 && (
                    <span className="tab-count" aria-label={`${unreadNotifications} nieprzeczytanych`}>
                      {unreadNotifications}
                    </span>
                  )}
                </a>
                {canManageEvents && (
                  <a
                    href="#/events"
                    className={`tab ${route === 'events' ? 'tab-active' : ''}`}
                    aria-current={route === 'events' ? 'page' : undefined}
                  >
                    Moje wydarzenia
                  </a>
                )}
                {isAdmin && (
                  <a
                    href="#/admin"
                    className={`tab ${route === 'admin' ? 'tab-active' : ''}`}
                    aria-current={route === 'admin' ? 'page' : undefined}
                  >
                    Administracja
                  </a>
                )}
              </div>
            </nav>

            {isCatalog ? (
              <EventsPage key="catalog" publicCatalog />
            ) : route === 'attendance' ? (
              <AttendancePage confirmationToken={attendanceToken} />
            ) : route === 'notifications' ? (
              <NotificationsPage onUnreadCountChange={handleUnreadCountChange} />
            ) : route === 'events' ? (
              <EventsPage key="manage" />
            ) : route === 'admin' ? (
              isAdmin ? (
                <AdminPage />
              ) : (
                <div className="empty-state">
                  <p>Ten widok jest dostępny tylko dla administratora.</p>
                  <a className="btn btn-primary" href="#/profile">
                    Przejdź do profilu
                  </a>
                </div>
              )
            ) : route === 'calendar' ? (
                <CalendarPage
                    user={auth.profile}
                    onUnauthorized={() => auth.endSession()}
                    onForbidden={() => auth.refreshProfile()}
                />
            ) : route === 'schedule' ? (
                <SchedulePage
                    user={auth.profile}
                    onUnauthorized={() => auth.endSession()}
                    onForbidden={() => auth.refreshProfile()}
                />
            ) : (
              <ProfilePage />
            )}
          </>
        )}
      </main>
    </div>
  );
}
