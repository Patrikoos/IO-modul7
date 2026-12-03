import React, { useState } from 'react';
import { accountsApi } from '../api/accountsApi.js';
import FormField from '../components/FormField.jsx';
import { ROLE_LABELS } from '../components/RoleBadge.jsx';
import { useFormState } from '../components/useFormState.js';
import {
  collectErrors,
  validateEmail,
  validateLogin,
  validateName,
  validateNewPassword
} from '../api/validation.js';

const RULES = {
  login: validateLogin,
  firstName: validateName,
  lastName: validateName,
  email: validateEmail,
  password: validateNewPassword
};

export default function RegisterPage({ onRegistered, adminRequest }) {
  const [role, setRole] = useState('PARTICIPANT');
  const [created, setCreated] = useState(null);
  const form = useFormState({
    login: '',
    firstName: '',
    lastName: '',
    email: '',
    password: '',
    passwordRepeat: ''
  });

  const handleSubmit = async (e) => {
    e.preventDefault();
    form.setErrorMessage('');

    const errors = created ? {} : collectErrors(form.values, RULES);
    if (!created && !errors.password && form.values.password !== form.values.passwordRepeat) {
      errors.passwordRepeat = 'Hasła nie są identyczne.';
    }
    form.setFieldErrors(errors);
    if (Object.keys(errors).length > 0) return;

    form.setSubmitting(true);
    let account = created;
    try {
      const { passwordRepeat: _repeat, ...payload } = form.values;
      if (!adminRequest) {
        onRegistered(await accountsApi.register(payload));
        return;
      }
      if (!account) {
        account = await adminRequest((sid) => accountsApi.createUser(sid, payload));
        setCreated(account);
        form.setValues((values) => ({ ...values, password: '', passwordRepeat: '' }));
      }
      if (account.role !== role) {
        await adminRequest((sid) => accountsApi.changeUserRole(sid, account.id, role));
      }
      onRegistered({ ...account, role });
    } catch (err) {
      form.setErrorMessage(
        account
          ? `Konto „${account.login}” utworzono jako uczestnika. Nie potwierdzono przypisania roli. ${err.message}`
          : err.status === 409
          ? 'Login lub adres e-mail jest już zajęty. Wybierz inne dane.'
          : err.message
      );
      form.setSubmitting(false);
    }
  };

  return (
    <div className="modal modal-narrow auth-card">
      <div className="modal-header">
        <h2>Utwórz konto</h2>
      </div>

      <form onSubmit={handleSubmit} className="modal-body" noValidate>
        {form.errorMessage && <div className="alert alert-error" role="alert">{form.errorMessage}</div>}

        {!created && (
          <>
            <FormField
              label="Login *"
              autoComplete="username"
              placeholder="np. anna.nowak"
              {...form.fieldProps('login')}
            />

            <div className="form-row">
              <FormField label="Imię *" autoComplete="given-name" {...form.fieldProps('firstName')} />
              <FormField label="Nazwisko *" autoComplete="family-name" {...form.fieldProps('lastName')} />
            </div>

            <FormField
              label="Adres e-mail *"
              type="email"
              autoComplete="email"
              placeholder="np. anna.nowak@uczelnia.edu.pl"
              {...form.fieldProps('email')}
            />

            <div className="form-row">
              <FormField
                label="Hasło *"
                type="password"
                autoComplete="new-password"
                hint="Minimum 8 znaków."
                {...form.fieldProps('password')}
              />
              <FormField
                label="Powtórz hasło *"
                type="password"
                autoComplete="new-password"
                {...form.fieldProps('passwordRepeat')}
              />
            </div>

          </>
        )}
        {adminRequest ? (
          <div className="form-group">
            <label htmlFor="create-user-role">Rola</label>
            <select id="create-user-role" value={role} disabled={form.submitting || Boolean(created)}
              onChange={(e) => setRole(e.target.value)}>
              {Object.entries(ROLE_LABELS).map(([value, label]) => (
                <option key={value} value={value}>{label}</option>
              ))}
            </select>
          </div>
        ) : (
          <p className="form-note">
            Nowe konto otrzymuje rolę uczestnika. Inne role nadaje administrator.
          </p>
        )}

        <div className="modal-footer">
          {!adminRequest && <a className="btn btn-secondary" href="#/login">
            Mam już konto
          </a>}
          <button type="submit" className="btn btn-primary" disabled={form.submitting}>
            {form.submitting ? 'Zapisywanie...' : created ? 'Ponów przypisanie roli'
              : adminRequest ? 'Utwórz użytkownika' : 'Zarejestruj się'}
          </button>
        </div>
      </form>
    </div>
  );
}
