import React from 'react';
import { useAuth } from '../auth/AuthProvider.jsx';
import FormField from '../components/FormField.jsx';
import { useFormState } from '../components/useFormState.js';

export default function LoginPage({ description = '' }) {
  const { signIn, notice } = useAuth();
  // notice.login: podpowiedź po rejestracji lub zmianie hasła
  const form = useFormState({ login: notice?.login ?? '', password: '' });

  const handleSubmit = async (e) => {
    e.preventDefault();
    form.setErrorMessage('');
    const errors = {};
    if (!form.values.login.trim()) errors.login = 'Podaj login.';
    if (!form.values.password) errors.password = 'Podaj hasło.';
    form.setFieldErrors(errors);
    if (Object.keys(errors).length > 0) return;

    form.setSubmitting(true);
    try {
      await signIn(form.values.login, form.values.password);
    } catch (err) {
      form.setErrorMessage(
        err.status === 401 ? 'Nieprawidłowy login lub hasło.' : err.message
      );
      form.setValues((prev) => ({ ...prev, password: '' }));
      form.setSubmitting(false);
    }
  };

  return (
    <>
      {notice && (
        <div className={`alert alert-${notice.type} auth-alert`} role="status">
          {notice.text}
        </div>
      )}
      <div className="modal modal-narrow auth-card">
        <div className="modal-header">
          <div>
            <h2>Zaloguj się</h2>
            {description && <p className="subtitle">{description}</p>}
          </div>
        </div>

        <form onSubmit={handleSubmit} className="modal-body" noValidate>
          {form.errorMessage && (
            <div className="alert alert-error" role="alert">
              {form.errorMessage}
            </div>
          )}

          <FormField label="Login *" autoComplete="username" {...form.fieldProps('login')} />
          <FormField
            label="Hasło *"
            type="password"
            autoComplete="current-password"
            {...form.fieldProps('password')}
          />

          <div className="modal-footer">
            <a className="btn btn-secondary" href="#/register">
              Utwórz konto
            </a>
            <button type="submit" className="btn btn-primary" disabled={form.submitting}>
              {form.submitting ? 'Logowanie...' : 'Zaloguj się'}
            </button>
          </div>
        </form>
      </div>
    </>
  );
}
