import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { request } from '../lib/api';
import { useStoredState } from '../lib/useStoredState';

const SessionContext = createContext(null);
export const useSession = () => useContext(SessionContext);

export const homeOf = (user) => `/app/${user.role.toLowerCase()}`;

/** Who is signed in. Each browser tab has its own session, so two tabs can use two accounts. */
export function SessionProvider({ children }) {
  const [user, setUser] = useStoredState('tomato-user', null);
  const [demo, setDemo] = useState(null);

  useEffect(() => {
    request('/api/demo').then(setDemo, () => setDemo(null)); // 404 when the demo is turned off
  }, []);

  const signIn = useCallback(
    async (email, password) =>
      setUser(await request('/api/auth/login', { method: 'POST', body: { email, password } })),
    [setUser],
  );

  const register = useCallback(
    async (details) => setUser(await request('/api/auth/register', { method: 'POST', body: details })),
    [setUser],
  );

  const signOut = useCallback(() => {
    sessionStorage.clear(); // also takes a rider offline
    setUser(null);
  }, [setUser]);

  const token = user?.token;
  /** Calls the backend as the current user. */
  const api = useCallback(
    async (path, options) => {
      try {
        return await request(path, { ...options, token });
      } catch (error) {
        if (error.status === 401) signOut();
        throw error;
      }
    },
    [token, signOut],
  );

  const value = useMemo(
    () => ({ user, demo, signIn, register, signOut, api }),
    [user, demo, signIn, register, signOut, api],
  );
  return <SessionContext.Provider value={value}>{children}</SessionContext.Provider>;
}
