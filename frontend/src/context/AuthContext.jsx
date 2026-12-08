import { createContext, useContext, useEffect, useState } from 'react';
import { authApi } from '../api/authApi';
import {
  getStoredToken,
  setStoredToken,
  setUnauthorizedHandler,
} from '../api/client';

const AuthContext = createContext(null);

export function AuthProvider({ children }) {
  const [user, setUser] = useState(null);
  const [loading, setLoading] = useState(Boolean(getStoredToken()));
  const [health, setHealth] = useState(null);

  async function refreshHealth() {
    try {
      const status = await authApi.getHealth();
      setHealth(status);
      return status;
    } catch {
      setHealth({ status: 'DOWN', service: 'worksy' });
      return null;
    }
  }

  async function refreshProfile() {
    const profile = await authApi.getMe();
    setUser(profile);
    return profile;
  }

  useEffect(() => {
    setUnauthorizedHandler(() => {
      setStoredToken(null);
      setUser(null);
    });
    refreshHealth();
  }, []);

  useEffect(() => {
    const token = getStoredToken();
    if (!token) {
      setLoading(false);
      return;
    }

    authApi
      .getMe()
      .then((profile) => setUser(profile))
      .catch(() => {
        setStoredToken(null);
        setUser(null);
      })
      .finally(() => setLoading(false));
  }, []);

  async function login(email, password) {
    const authData = await authApi.login({ email, password });
    setStoredToken(authData.accessToken);
    setUser(authData.employee);
    refreshHealth();
    return authData.employee;
  }

  async function logout() {
    try {
      if (getStoredToken()) {
        await authApi.logout();
      }
    } catch {
      // Clear local session even if token already expired
    } finally {
      setStoredToken(null);
      setUser(null);
    }
  }

  return (
    <AuthContext.Provider
      value={{ user, loading, health, login, logout, refreshProfile, refreshHealth }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used inside AuthProvider');
  }
  return ctx;
}
