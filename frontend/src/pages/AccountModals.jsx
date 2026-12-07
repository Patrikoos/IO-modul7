import React, { useState } from 'react';
import { accountsApi } from '../api/accountsApi.js';
import {
  collectErrors,
  validateEmail,
  validateExistingPassword,
  validateLogin,
  validateName,
  validateNewPassword
} from '../api/validation.js';
import { useAuth } from '../auth/AuthProvider.jsx';
import { navigate } from '../auth/navigation.js';
import FormField from '../components/FormField.jsx';
import Modal from '../components/Modal.jsx';
import { useFormState } from '../components/useFormState.js';

function FormFooter({ onClose, submitting, label }) {
  return (
    <div className="modal-footer">
      <button type="button" className="btn btn-secondary" onClick={onClose} disabled={submitting}>
        Anuluj
      </button>
      <button type="submit" className="btn btn-primary" disabled={submitting}>
        {submitting ? 'Zapisywanie...' : label}
      </button>
    </div>
  );
}

// Wspólny przebieg: walidacja lokalna → żądanie → komunikat. 401/403 obsługuje withSession.
async function submitForm(form, rules, send, conflictMessage) {
  form.setErrorMessage('');
  const errors = collectErrors(form.values, rules);
  form.setFieldErrors(errors);
  if (Object.keys(errors).length > 0) return false;

  form.setSubmitting(true);
  try {
    await send();
    return true;
  } catch (err) {
    form.setErrorMessage(err.status === 409 && conflictMessage ? conflictMessage : err.message);
    form.setSubmitting(false);
    return false;
  }
}

export function AdminAccountModal({ user, deleting, onClose, onSaved }) {
  const { profile, withSession, refreshProfile, endSession } = useAuth();
  const [mode, setMode] = useState(deleting ? 'delete' : 'login');
  const confirmingDelete = mode === 'delete';
  const form = useFormState({ newLogin: user.login, newPassword: '', repeatedPassword: '' });
  const close = () => { if (!form.submitting) onClose(); };
  const isSelf = profile.id === user.id;
  const labels = { login: 'Zmień login', password: 'Zmień hasło', delete: 'Usuń konto' };

  const handleSubmit = async (e) => {
    e.preventDefault();
    const { newLogin, newPassword, repeatedPassword } = form.values;
    const rules = mode === 'login' ? { newLogin: validateLogin } : {};
    if (mode === 'password') {
      rules.newPassword = validateNewPassword;
      if (newPassword !== repeatedPassword) rules.repeatedPassword = () => 'Hasła nie są identyczne.';
    }

    const saved = await submitForm(form, rules, () => withSession((sid) => {
      if (mode === 'login') return accountsApi.changeUserLogin(sid, user.id, newLogin);
      if (mode === 'password') return accountsApi.resetUserPassword(sid, user.id, newPassword);
      return accountsApi.deleteUser(sid, user.id);
    }), mode === 'login' ? 'Ten login jest zajęty.' : undefined);

    if (!saved) return;
    if (isSelf && mode !== 'login') {
      endSession({
        type: 'success',
        text: mode === 'delete' ? 'Konto zostało usunięte.' : 'Hasło zostało zmienione. Zaloguj się ponownie.',
        login: mode === 'password' ? user.login : ''
      });
      navigate('login');
      return;
    }
    if (isSelf) await refreshProfile().catch(() => {});
    const messages = { login: 'Zmieniono login.', password: 'Zmieniono hasło i zakończono sesje konta.',
      delete: 'Usunięto konto.' };
    onSaved(messages[mode]);
  };

  return (
    <Modal title={`${deleting ? 'Usuń konto' : 'Edytuj konto'} „${user.login}”`} onClose={close}>
      <form className="modal-body" onSubmit={handleSubmit} noValidate>
        {!deleting && (
          <div className="tabs">
            {['login', 'password', 'delete'].map((option) => (
              <button key={option} type="button" className={`tab ${mode === option ? 'tab-active' : ''}`}
                aria-pressed={mode === option} disabled={form.submitting} onClick={() => {
                  setMode(option);
                  form.setErrorMessage('');
                  form.setFieldErrors({});
                  form.setValues({ newLogin: user.login, newPassword: '', repeatedPassword: '' });
                }}>
                {labels[option]}
              </button>
            ))}
          </div>
        )}
        {form.errorMessage && <div className="alert alert-error" role="alert">{form.errorMessage}</div>}
        {mode === 'login' && <FormField label="Nowy login" {...form.fieldProps('newLogin')} />}
        {mode === 'password' && (
          <>
            <FormField label="Nowe hasło" type="password" autoComplete="new-password"
              hint="Minimum 8 znaków." {...form.fieldProps('newPassword')} />
            <FormField label="Powtórz hasło" type="password" autoComplete="new-password"
              {...form.fieldProps('repeatedPassword')} />
            <p className="form-note">Zapis zakończy wszystkie sesje tego konta.</p>
          </>
        )}
        {confirmingDelete && <p>Czy na pewno usunąć {isSelf ? 'swoje konto' : `konto „${user.login}”`}? Tej operacji nie można cofnąć.</p>}
        <div className="modal-footer">
          <button type="button" className="btn btn-secondary" disabled={form.submitting} onClick={close}>Anuluj</button>
          <button type="submit" className={`btn ${confirmingDelete ? 'btn-danger' : 'btn-primary'}`}
            disabled={form.submitting}>{form.submitting ? 'Zapisywanie...' : labels[mode]}</button>
        </div>
      </form>
    </Modal>
  );
}

export function EditProfileModal({ onClose, onSaved }) {
  const { profile, withSession, refreshProfile } = useAuth();
  const form = useFormState({
    firstName: profile.firstName,
    lastName: profile.lastName,
    email: profile.email
  });

  const handleSubmit = async (e) => {
    e.preventDefault();
    const saved = await submitForm(
      form,
      { firstName: validateName, lastName: validateName, email: validateEmail },
      () => withSession((sid) => accountsApi.updateProfile(sid, form.values)),
      'Ten adres e-mail jest używany przez inne konto.'
    );
    if (saved) {
      await refreshProfile().catch(() => {});
      onSaved('Zapisano dane profilu.');
    }
  };

  return (
    <Modal title="Edytuj dane" onClose={onClose}>
      <form onSubmit={handleSubmit} className="modal-body" noValidate>
        {form.errorMessage && <div className="alert alert-error">{form.errorMessage}</div>}
        <div className="form-row">
          <FormField label="Imię *" autoComplete="given-name" {...form.fieldProps('firstName')} />
          <FormField label="Nazwisko *" autoComplete="family-name" {...form.fieldProps('lastName')} />
        </div>
        <FormField label="Adres e-mail *" type="email" autoComplete="email" {...form.fieldProps('email')} />
        <FormFooter onClose={onClose} submitting={form.submitting} label="Zapisz zmiany" />
      </form>
    </Modal>
  );
}

export function ChangeLoginModal({ onClose, onSaved }) {
  const { profile, withSession, refreshProfile } = useAuth();
  const form = useFormState({ newLogin: profile.login });

  const handleSubmit = async (e) => {
    e.preventDefault();
    const saved = await submitForm(
      form,
      { newLogin: validateLogin },
      () => withSession((sid) => accountsApi.changeLogin(sid, form.values.newLogin)),
      'Ten login jest zajęty.'
    );
    if (saved) {
      await refreshProfile().catch(() => {});
      onSaved('Zmieniono login. Użyj go przy kolejnym logowaniu.');
    }
  };

  return (
    <Modal title="Zmień login" onClose={onClose}>
      <form onSubmit={handleSubmit} className="modal-body" noValidate>
        {form.errorMessage && <div className="alert alert-error">{form.errorMessage}</div>}
        <FormField
          label="Nowy login *"
          autoComplete="username"
          hint="Bieżąca sesja pozostaje aktywna."
          {...form.fieldProps('newLogin')}
        />
        <FormFooter onClose={onClose} submitting={form.submitting} label="Zmień login" />
      </form>
    </Modal>
  );
}

export function ChangePasswordModal({ onClose }) {
  const { profile, session, endSession, refreshProfile } = useAuth();
  const form = useFormState({ oldPassword: '', newPassword: '', newPasswordRepeat: '' });

  const handleSubmit = async (e) => {
    e.preventDefault();
    const { values } = form;
    const rules = {
      oldPassword: validateExistingPassword,
      newPassword: (value) => value && value === values.oldPassword
        ? 'Podane hasło jest identyczne jak poprzednie hasło'
        : validateNewPassword(value)
    };
    if (values.newPassword !== values.newPasswordRepeat) {
      rules.newPasswordRepeat = () => 'Hasła nie są identyczne.';
    }
    // Bez withSession: 401 może tu oznaczać błędne stare hasło przy nadal ważnej sesji.
    const changed = await submitForm(form, rules, async () => {
      try {
        await accountsApi.changePassword(session.sessionId, values.oldPassword, values.newPassword);
      } catch (err) {
        if (err.status !== 401) throw err;
        try {
          await refreshProfile(); // 401 tutaj kończy sesję w AuthProvider
        } catch (checkErr) {
          if (checkErr.status === 401) throw checkErr;
          throw new Error('Nie udało się ustalić, czy sesja jest nadal ważna. Spróbuj ponownie.');
        }
        form.setFieldErrors({ oldPassword: 'Nieprawidłowe obecne hasło.' });
        throw new Error('Hasło nie zostało zmienione.');
      }
    });
    if (changed) {
      // Backend unieważnił wszystkie sesje konta, również bieżącą.
      endSession({
        type: 'success',
        text: 'Hasło zostało zmienione, a wszystkie sesje zakończone. Zaloguj się nowym hasłem.',
        login: profile.login
      });
      navigate('login');
    }
  };

  return (
    <Modal title="Zmień hasło" onClose={onClose}>
      <form onSubmit={handleSubmit} className="modal-body" noValidate>
        {form.errorMessage && <div className="alert alert-error">{form.errorMessage}</div>}
        <FormField
          label="Obecne hasło *"
          type="password"
          autoComplete="current-password"
          {...form.fieldProps('oldPassword')}
        />
        <div className="form-row">
          <FormField
            label="Nowe hasło *"
            type="password"
            autoComplete="new-password"
            hint="Minimum 8 znaków."
            {...form.fieldProps('newPassword')}
          />
          <FormField
            label="Powtórz nowe hasło *"
            type="password"
            autoComplete="new-password"
            {...form.fieldProps('newPasswordRepeat')}
          />
        </div>
        <p className="form-note">
          Po zmianie hasła wszystkie sesje tego konta zostaną zakończone i trzeba będzie zalogować się
          ponownie.
        </p>
        <FormFooter onClose={onClose} submitting={form.submitting} label="Zmień hasło" />
      </form>
    </Modal>
  );
}
