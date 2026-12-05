import React, { useCallback, useEffect, useMemo, useState } from 'react';
import { createNotificationsApi } from '../api/notificationsApi.js';
import { useAuth } from '../auth/AuthProvider.jsx';

const TYPE_LABELS = {
  REGISTRATION_CONFIRMED: 'Zapis',
  WAITLIST_PROMOTED: 'Lista rezerwowa',
  EVENT_PUBLISHED: 'Nowe wydarzenie',
  EVENT_UPDATED: 'Zmiana terminu',
  EVENT_CANCELLED: 'Odwołanie',
  EVENT_REMINDER: 'Przypomnienie'
};

const TYPE_BADGES = {
  REGISTRATION_CONFIRMED: 'badge-published',
  WAITLIST_PROMOTED: 'badge-published',
  EVENT_PUBLISHED: 'badge-draft',
  EVENT_UPDATED: 'badge-archived',
  EVENT_CANCELLED: 'notification-badge-cancelled',
  EVENT_REMINDER: 'badge-draft'
};

function formatDate(value) {
  if (!value) return '';
  const date = new Date(value);
  return Number.isNaN(date.getTime())
    ? ''
    : new Intl.DateTimeFormat('pl-PL', { dateStyle: 'medium', timeStyle: 'short' }).format(date);
}

export default function NotificationsPage({ onUnreadCountChange = () => {} }) {
  const { withSession } = useAuth();
  const notificationsApi = useMemo(() => createNotificationsApi(undefined, undefined, withSession), [withSession]);

  const [notifications, setNotifications] = useState([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [onlyUnread, setOnlyUnread] = useState(false);
  const [savingId, setSavingId] = useState('');
  const [markingAll, setMarkingAll] = useState(false);

  const unreadCount = notifications.filter((notification) => !notification.read).length;
  useEffect(() => { if (!loading) onUnreadCountChange(unreadCount); }, [loading, unreadCount, onUnreadCountChange]);

  const loadNotifications = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      setNotifications(await notificationsApi.getMyNotifications() || []);
    } catch (err) {
      setError(err.message || 'Nie udało się pobrać powiadomień.');
    } finally {
      setLoading(false);
    }
  }, [notificationsApi]);

  useEffect(() => { loadNotifications(); }, [loadNotifications]);

  const markAsRead = async (notificationId) => {
    setSavingId(notificationId);
    setError('');
    try {
      const updated = await notificationsApi.markAsRead(notificationId);
      setNotifications((current) => current.map((notification) =>
        notification.id === notificationId ? { ...notification, ...updated, read: true } : notification));
    } catch (err) {
      setError(err.message || 'Nie udało się oznaczyć powiadomienia.');
    } finally {
      setSavingId('');
    }
  };

  const markAllAsRead = async () => {
    setMarkingAll(true);
    setError('');
    try {
      await notificationsApi.markAllAsRead();
      setNotifications((current) => current.map((notification) => ({ ...notification, read: true })));
    } catch (err) {
      setError(err.message || 'Nie udało się oznaczyć powiadomień.');
    } finally {
      setMarkingAll(false);
    }
  };

  const visible = onlyUnread ? notifications.filter((notification) => !notification.read) : notifications;

  return (
    <section className="notifications-page">
      <div className="toolbar">
        <div>
          <h1>Powiadomienia</h1>
          <p className="subtitle">Zapisy, zmiany terminów, odwołania i przypomnienia o Twoich wydarzeniach.</p>
        </div>
        <div className="action-group">
          <button type="button" className="btn btn-secondary btn-sm" onClick={loadNotifications} disabled={loading}>
            {loading ? 'Odświeżanie...' : 'Odśwież'}
          </button>
          <button type="button" className="btn btn-primary btn-sm" onClick={markAllAsRead}
            disabled={markingAll || unreadCount === 0}>
            {markingAll ? 'Zapisywanie...' : 'Oznacz wszystkie jako przeczytane'}
          </button>
        </div>
      </div>

      {error && <div className="alert alert-error" role="alert">{error}</div>}

      <div className="stats-grid">
        <div className="stat-card"><span className="stat-label">Wszystkie</span><strong className="stat-value">{notifications.length}</strong></div>
        <div className="stat-card"><span className="stat-label">Nieprzeczytane</span><strong className="stat-value stat-published">{unreadCount}</strong></div>
      </div>

      <div className="tabs notifications-filter" role="group" aria-label="Filtr powiadomień">
        <button type="button" className={`tab ${!onlyUnread ? 'tab-active' : ''}`} aria-pressed={!onlyUnread}
          onClick={() => setOnlyUnread(false)}>Wszystkie</button>
        <button type="button" className={`tab ${onlyUnread ? 'tab-active' : ''}`} aria-pressed={onlyUnread}
          onClick={() => setOnlyUnread(true)}>Nieprzeczytane</button>
      </div>

      {loading ? <div className="empty-state">Pobieranie powiadomień...</div> : visible.length === 0 ? (
        <div className="empty-state">{onlyUnread ? 'Nie masz nieprzeczytanych powiadomień.' : 'Nie masz jeszcze żadnych powiadomień.'}</div>
      ) : (
        <ul className="notifications-list">
          {visible.map((notification) => (
            <li key={notification.id}>
              <article className={`event-card notification-item ${notification.read ? '' : 'notification-unread'}`}>
                <div className="event-card-header">
                  <div>
                    <h3 className="event-title">{notification.title}</h3>
                    <span className="subtitle">{formatDate(notification.createdAt)}</span>
                  </div>
                  <span className={`badge ${TYPE_BADGES[notification.type] || 'badge-draft'}`}>
                    {TYPE_LABELS[notification.type] || notification.type}
                  </span>
                </div>
                <p className="notification-message">{notification.message}</p>
                <div className="action-group">
                  {notification.read ? (
                    <span className="subtitle">Przeczytane</span>
                  ) : (
                    <button type="button" className="btn btn-secondary btn-sm" disabled={savingId === notification.id}
                      onClick={() => markAsRead(notification.id)}>
                      {savingId === notification.id ? 'Zapisywanie...' : 'Oznacz jako przeczytane'}
                    </button>
                  )}
                </div>
              </article>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}
