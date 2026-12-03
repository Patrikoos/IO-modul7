import React, {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useMemo,
  useState
} from 'react';
import { accountsApi } from '../api/accountsApi.js';

// Uzgodnione: token i expiresAt w sessionStorage (przeżywa odświeżenie tej samej karty).
const STORAGE_KEY = 'eduevent.session';
const SESSION_EXPIRED = {
  type: 'error',
  text: 'Sesja wygasła lub została unieważniona. Zaloguj się ponownie.'
};
const MAX_TIMEOUT_MS = 2 ** 31 - 1;

const AuthContext = createContext(null);

export const useAuth = () => useContext(AuthContext);

function readSession() {
  try {
    const stored = JSON.parse(sessionStorage.getItem(STORAGE_KEY));
    return stored?.sessionId ? stored : null;
  } catch {
    return null;
  }
}

const currentSessionId = () => readSession()?.sessionId;

export function AuthProvider({ children }) {
  // status: checking | anonymous | authenticated | error
  const [state, setState] = useState(() => ({
    status: readSession() ? 'checking' : 'anonymous'
  }));
  // Komunikat dla ekranu logowania (wylogowanie, wygaśnięcie, zmiana hasła).
  const [notice, setNotice] = useState(null);

  const endSession = useCallback((message = null) => {
    sessionStorage.removeItem(STORAGE_KEY);
    setState({ status: 'anonymous' });
    setNotice(message);
  }, []);

  // O ważności sesji rozstrzyga serwer: widok prywatny pokazujemy dopiero po 200 z /users/me.
  const restore = useCallback(async () => {
    const session = readSession();
    if (!session) {
      setState({ status: 'anonymous' });
      return;
    }
    setState({ status: 'checking' });
    try {
      const profile = await accountsApi.getProfile(session.sessionId);
      setState({ status: 'authenticated', session, profile });
    } catch (err) {
      if (err.status === 401) endSession(SESSION_EXPIRED);
      else setState({ status: 'error', error: err.message });
    }
  }, [endSession]);

  useEffect(() => {
    restore();
  }, [restore]);

  const signIn = useCallback(
    async (login, password) => {
      const session = await accountsApi.login(login, password);
      sessionStorage.setItem(STORAGE_KEY, JSON.stringify(session));
      setNotice(null);
      await restore();
    },
    [restore]
  );

  // Rzuca przy błędzie sieci: unieważnienie nie zostało potwierdzone, UI pokazuje ponowienie.
  const signOut = useCallback(async () => {
    try {
      await accountsApi.logout(currentSessionId());
    } catch (err) {
      if (err.status !== 401) throw err;
    }
    endSession({ type: 'success', text: 'Wylogowano.' });
  }, [endSession]);

  const refreshProfile = useCallback(async () => {
    try {
      const profile = await accountsApi.getProfile(currentSessionId());
      setState((prev) =>
        prev.status === 'authenticated' ? { ...prev, profile } : prev
      );
      return profile;
    } catch (err) {
      if (err.status === 401) endSession(SESSION_EXPIRED);
      throw err;
    }
  }, [endSession]);

  // Wspólna obsługa operacji chronionych: 401 kończy sesję, 403 odświeża rolę i widoki.
  const withSession = useCallback(
    async (operation) => {
      try {
        return await operation(currentSessionId());
      } catch (err) {
        if (err.status === 401) endSession(SESSION_EXPIRED);
        if (err.status === 403) await refreshProfile().catch(() => {});
        throw err;
      }
    },
    [endSession, refreshProfile]
  );

  const expiresAt = state.session?.expiresAt;
  useEffect(() => {
    if (!expiresAt) return undefined;
    // Po expiresAt pytamy serwer zamiast ufać zegarowi przeglądarki.
    const delay = Math.min(
      Math.max(Date.parse(expiresAt) - Date.now() + 1000, 0),
      MAX_TIMEOUT_MS
    );
    const timer = setTimeout(() => refreshProfile().catch(() => {}), delay);
    return () => clearTimeout(timer);
  }, [expiresAt, refreshProfile]);

  const authenticated = state.status === 'authenticated';
  useEffect(() => {
    if (!authenticated) return undefined;
    // Powrót do karty: rola lub ważność sesji mogły się zmienić.
    const onVisible = () => {
      if (document.visibilityState === 'visible') refreshProfile().catch(() => {});
    };
    document.addEventListener('visibilitychange', onVisible);
    return () => document.removeEventListener('visibilitychange', onVisible);
  }, [authenticated, refreshProfile]);

  const value = useMemo(
    () => ({
      ...state,
      notice,
      setNotice,
      signIn,
      signOut,
      restore,
      endSession,
      refreshProfile,
      withSession
    }),
    [state, notice, signIn, signOut, restore, endSession, refreshProfile, withSession]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}
