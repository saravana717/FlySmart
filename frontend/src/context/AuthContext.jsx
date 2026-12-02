import { createContext, useCallback, useContext, useEffect, useMemo, useState } from 'react';
import { fetchCurrentUser, loginUser, registerUser } from '../api/authApi';
import { tokenStorage } from '../utils/tokenStorage';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [token, setToken] = useState(() => tokenStorage.getToken());
  const [isLoading, setIsLoading] = useState(() => Boolean(tokenStorage.getToken()));

  const clearSession = useCallback(() => {
    tokenStorage.clearToken();
    setToken(null);
    setUser(null);
  }, []);

  const hydrateSession = useCallback(async () => {
    const storedToken = tokenStorage.getToken();
    if (!storedToken) {
      setIsLoading(false);
      return;
    }

    setIsLoading(true);
    try {
      const profile = await fetchCurrentUser();
      setToken(storedToken);
      setUser(profile);
    } catch {
      clearSession();
    } finally {
      setIsLoading(false);
    }
  }, [clearSession]);

  useEffect(() => {
    hydrateSession();
  }, [hydrateSession]);

  useEffect(() => {
    const handleUnauthorized = () => {
      clearSession();
    };
    window.addEventListener('flysmart:unauthorized', handleUnauthorized);
    return () => window.removeEventListener('flysmart:unauthorized', handleUnauthorized);
  }, [clearSession]);

  const login = useCallback(async (credentials) => {
    const authData = await loginUser(credentials);
    tokenStorage.setToken(authData.accessToken);
    setToken(authData.accessToken);
    setUser(authData.user);
    return authData;
  }, []);

  const register = useCallback(async (payload) => {
    const authData = await registerUser(payload);
    tokenStorage.setToken(authData.accessToken);
    setToken(authData.accessToken);
    setUser(authData.user);
    return authData;
  }, []);

  const logout = useCallback(() => {
    clearSession();
  }, [clearSession]);

  const value = useMemo(
    () => ({
      user,
      token,
      isAuthenticated: Boolean(user && token),
      isAdmin: user?.role === 'ADMIN',
      isLoading,
      login,
      register,
      logout,
      refreshProfile: hydrateSession,
    }),
    [user, token, isLoading, login, register, logout, hydrateSession]
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error('useAuth must be used within an AuthProvider.');
  }
  return context;
}
