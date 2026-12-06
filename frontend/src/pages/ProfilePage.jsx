import React, { useEffect, useState } from 'react';
import { useAuth } from '../auth/AuthProvider.jsx';
import RoleBadge from '../components/RoleBadge.jsx';
import { ChangeLoginModal, ChangePasswordModal, EditProfileModal } from './AccountModals.jsx';

const MODALS = {
  profile: EditProfileModal,
  login: ChangeLoginModal,
  password: ChangePasswordModal
};

export default function ProfilePage() {
  const { profile } = useAuth();
  const [openModal, setOpenModal] = useState(null);
  const [feedback, setFeedback] = useState('');

  useEffect(() => {
    if (!feedback) return undefined;
    const timer = setTimeout(() => setFeedback(''), 4000);
    return () => clearTimeout(timer);
  }, [feedback]);

  const ActiveModal = MODALS[openModal];

  return (
    <>
      {feedback && (
        <div className="alert alert-success" role="status">
          {feedback}
        </div>
      )}
      <h1>Mój profil</h1>
      <section className="event-card">
        <div className="panel-header">
          <div className="details-title-wrap">
            <h2 className="event-title">
              {profile.firstName} {profile.lastName}
            </h2>
            <RoleBadge role={profile.role} />
          </div>
        </div>

        <div className="details-grid">
          <div>
            <span className="detail-label">Login</span>
            <p className="detail-value">{profile.login}</p>
          </div>
          <div>
            <span className="detail-label">Adres e-mail</span>
            <p className="detail-value">{profile.email}</p>
          </div>
        </div>

        <div className="event-actions">
          <button type="button" className="btn btn-sm btn-secondary" onClick={() => setOpenModal('profile')}>
            Edytuj dane
          </button>
          <button type="button" className="btn btn-sm btn-secondary" onClick={() => setOpenModal('login')}>
            Zmień login
          </button>
          <button type="button" className="btn btn-sm btn-warning" onClick={() => setOpenModal('password')}>
            Zmień hasło
          </button>
        </div>
      </section>

      {ActiveModal && (
        <ActiveModal
          onClose={() => setOpenModal(null)}
          onSaved={(message) => {
            setOpenModal(null);
            setFeedback(message);
          }}
        />
      )}
    </>
  );
}
