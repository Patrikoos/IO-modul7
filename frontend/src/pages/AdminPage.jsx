import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { accountsApi } from '../api/accountsApi.js';
import { useAuth } from '../auth/AuthProvider.jsx';
import { navigate } from '../auth/navigation.js';
import RoleBadge, { ROLE_LABELS } from '../components/RoleBadge.jsx';
import { AdminAccountModal } from './AccountModals.jsx';
import RegisterPage from './RegisterPage.jsx';

// Układ listy z App.jsx projektu referencyjnego: statystyki, zakładki, wyszukiwarka, siatka kart.
const ROLE_FILTERS = [
  { key: 'ALL', label: 'Wszystkie' },
  { key: 'ADMIN', label: 'Administratorzy' },
  { key: 'ORGANIZER', label: 'Organizatorzy' },
  { key: 'PARTICIPANT', label: 'Uczestnicy' }
];

const byName = (a, b) =>
  a.lastName.localeCompare(b.lastName, 'pl') || a.firstName.localeCompare(b.firstName, 'pl');

export default function AdminPage() {
  const { profile, withSession, refreshProfile } = useAuth();
  const [users, setUsers] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [feedback, setFeedback] = useState('');
  const [roleFilter, setRoleFilter] = useState('ALL');
  const [searchQuery, setSearchQuery] = useState('');
  const [pendingRoles, setPendingRoles] = useState({});
  const [savingId, setSavingId] = useState(null);
  const [panel, setPanel] = useState('list');
  const [accountAction, setAccountAction] = useState(null);
  const [createFormVersion, setCreateFormVersion] = useState(0);

  const loadData = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await withSession((sid) => accountsApi.getAllUsers(sid));
      setUsers([...data].sort(byName));
      setPendingRoles({});
    } catch (err) {
      setError(err.message || 'Nie udało się pobrać listy kont.');
    } finally {
      setLoading(false);
    }
  }, [withSession]);

  useEffect(() => {
    loadData();
  }, [loadData]);

  useEffect(() => {
    if (!feedback) return undefined;
    const timer = setTimeout(() => setFeedback(''), 4000);
    return () => clearTimeout(timer);
  }, [feedback]);

  const stats = useMemo(() => {
    const count = (role) => users.filter((u) => u.role === role).length;
    return {
      all: users.length,
      admin: count('ADMIN'),
      organizer: count('ORGANIZER'),
      participant: count('PARTICIPANT')
    };
  }, [users]);

  const filteredUsers = useMemo(() => {
    const q = searchQuery.trim().toLowerCase();
    return users.filter((u) => {
      if (roleFilter !== 'ALL' && u.role !== roleFilter) return false;
      if (!q) return true;
      return [u.login, u.email, `${u.firstName} ${u.lastName}`].some((v) =>
        v.toLowerCase().includes(q)
      );
    });
  }, [users, roleFilter, searchQuery]);

  const handleSaveRole = async (user) => {
    const role = pendingRoles[user.id];
    const isSelf = user.id === profile.id;
    if (
      isSelf &&
      role !== 'ADMIN' &&
      !window.confirm(
        `Odbierasz sobie rolę administratora (nowa rola: ${ROLE_LABELS[role]}). Stracisz dostęp do tego panelu. Kontynuować?`
      )
    ) {
      return;
    }

    setSavingId(user.id);
    setError('');
    try {
      await withSession((sid) => accountsApi.changeUserRole(sid, user.id, role));
      if (isSelf) {
        // Zmiana własnej roli: od razu aktualizujemy profil i widoki.
        const fresh = await refreshProfile();
        if (fresh.role !== 'ADMIN') {
          navigate('profile');
          return;
        }
      }
      setFeedback(
        `Zmieniono rolę konta „${user.login}” na: ${ROLE_LABELS[role]}.`
      );
      await loadData();
    } catch (err) {
      if (err.status === 404) {
        setError(`Konto „${user.login}” już nie istnieje. Odświeżono listę.`);
        await loadData();
      } else {
        setError(err.message);
      }
    } finally {
      setSavingId(null);
    }
  };

  return (
    <>
      <h1>Administracja</h1>
      <div className="toolbar">
        <div className="tabs" aria-label="Administracja kontami">
          <button type="button" className={`tab ${panel === 'list' ? 'tab-active' : ''}`}
            aria-pressed={panel === 'list'} onClick={() => { setPanel('list'); loadData(); }}>
            Lista użytkowników
          </button>
          <button type="button" className={`tab ${panel === 'create' ? 'tab-active' : ''}`}
            aria-pressed={panel === 'create'} onClick={() => setPanel('create')}>
            Utwórz użytkownika
          </button>
        </div>
      </div>
      <div hidden={panel !== 'create'}>
        <RegisterPage adminRequest={withSession} onRegistered={(user) => {
          setCreateFormVersion((version) => version + 1);
          setPanel('list');
          setFeedback(`Utworzono konto „${user.login}” z rolą ${ROLE_LABELS[user.role]}.`);
          loadData();
        }} key={createFormVersion} />
      </div>
      {panel === 'list' && <>
      <section className="stats-grid">
        <div className="stat-card">
          <span className="stat-label">Wszystkie konta</span>
          <strong className="stat-value">{stats.all}</strong>
        </div>
        <div className="stat-card">
          <span className="stat-label">Administratorzy</span>
          <strong className="stat-value">{stats.admin}</strong>
        </div>
        <div className="stat-card">
          <span className="stat-label">Organizatorzy</span>
          <strong className="stat-value stat-organizer">{stats.organizer}</strong>
        </div>
        <div className="stat-card">
          <span className="stat-label">Uczestnicy</span>
          <strong className="stat-value stat-draft">{stats.participant}</strong>
        </div>
      </section>

      {feedback && (
        <div className="alert alert-success" role="status">
          {feedback}
        </div>
      )}
      {error && (
        <div className="alert alert-error alert-row" role="alert">
          <span>{error}</span>
          <button type="button" className="btn btn-sm btn-secondary" onClick={loadData}>
            Odśwież
          </button>
        </div>
      )}

      <section className="toolbar">
        <div className="tabs">
          {ROLE_FILTERS.map((f) => (
            <button
              key={f.key}
              type="button"
              className={`tab ${roleFilter === f.key ? 'tab-active' : ''}`}
              aria-pressed={roleFilter === f.key}
              onClick={() => setRoleFilter(f.key)}
            >
              {f.label}
            </button>
          ))}
        </div>

        <input
          type="search"
          className="search-input"
          placeholder="Szukaj po nazwisku, loginie, e-mailu..."
          aria-label="Szukaj kont"
          value={searchQuery}
          onChange={(e) => setSearchQuery(e.target.value)}
        />
      </section>

      {loading ? (
        <div className="empty-state">Ładowanie kont...</div>
      ) : filteredUsers.length === 0 ? (
        <div className="empty-state">
          <p>Brak kont spełniających wybrane kryteria.</p>
          {(roleFilter !== 'ALL' || searchQuery) && (
            <button
              type="button"
              className="btn btn-secondary"
              onClick={() => {
                setRoleFilter('ALL');
                setSearchQuery('');
              }}
            >
              Wyczyść filtry
            </button>
          )}
        </div>
      ) : (
        <div className="events-grid">
          {filteredUsers.map((user) => {
            const selected = pendingRoles[user.id] ?? user.role;
            const isSelf = user.id === profile.id;
            const saving = savingId === user.id;
            return (
              <article key={user.id} className="event-card">
                <div className="event-card-header">
                  {isSelf ? <span className="category-tag">Twoje konto</span> : <span />}
                  <RoleBadge role={user.role} />
                </div>

                <h3 className="event-title">
                  {user.firstName} {user.lastName}
                </h3>

                <ul className="event-meta">
                  <li>
                    <strong>Login:</strong> {user.login}
                  </li>
                  <li>
                    <strong>E-mail:</strong> {user.email}
                  </li>
                  <li className="detail-mono">{user.id}</li>
                </ul>

                <div className="event-actions role-actions">
                  <div className="form-group">
                    <label htmlFor={`role-${user.id}`}>Rola</label>
                    <select
                      id={`role-${user.id}`}
                      value={selected}
                      disabled={saving}
                      onChange={(e) =>
                        setPendingRoles((prev) => ({ ...prev, [user.id]: e.target.value }))
                      }
                    >
                      {Object.entries(ROLE_LABELS).map(([value, label]) => (
                        <option key={value} value={value}>
                          {label}
                        </option>
                      ))}
                    </select>
                  </div>
                  <button
                    type="button"
                    className="btn btn-primary"
                    disabled={saving || selected === user.role}
                    onClick={() => handleSaveRole(user)}
                  >
                    {saving ? 'Zapisywanie...' : 'Zapisz rolę'}
                  </button>
                </div>
                <div className="event-actions">
                  <button type="button" className="btn btn-secondary"
                    onClick={() => setAccountAction({ user, deleting: false })}>
                    Edytuj konto
                  </button>
                  <button type="button" className="btn btn-danger" aria-label={`Usuń konto ${user.login}`}
                    onClick={() => setAccountAction({ user, deleting: true })}>
                    <svg aria-hidden="true" width="16" height="16" viewBox="0 0 24 24" fill="none"
                      stroke="currentColor" strokeWidth="2" strokeLinecap="round" strokeLinejoin="round">
                      <path d="M3 6h18M9 6V3h6v3m4 0-1 15H6L5 6m5 4v7m4-7v7" />
                    </svg>
                  </button>
                </div>
              </article>
            );
          })}
        </div>
      )}
      </>}
      {accountAction && <AdminAccountModal {...accountAction} onClose={() => setAccountAction(null)}
        onSaved={(message) => {
          setAccountAction(null);
          setFeedback(message);
          loadData();
        }} />}
    </>
  );
}
