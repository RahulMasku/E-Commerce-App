import React, { createContext, useCallback, useContext, useEffect, useState } from 'react';
import { authApi, customerApi } from '../api/services';
import { tokenStore } from '../api/client';
import type { UserProfile } from '../types/api';

interface AuthContextValue {
  user: UserProfile | null;
  isAuthenticated: boolean;
  isAdmin: boolean;
  loading: boolean;
  login: (email: string, password: string) => Promise<UserProfile>;
  register: (email: string, password: string, fullName: string) => Promise<UserProfile>;
  logout: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined);

export function AuthProvider({ children }: { children: React.ReactNode }) {
  const [user, setUser] = useState<UserProfile | null>(null);
  const [loading, setLoading] = useState(true);

  const clearSession = useCallback(() => {
    tokenStore.clear();
    setUser(null);
  }, []);

  useEffect(() => {
    tokenStore.setOnAuthFailure(clearSession);
    const hasRefresh = !!tokenStore.getRefreshToken();
    if (!hasRefresh) {
      setLoading(false);
      return;
    }
    // Attempt silent refresh on mount (access token is memory-only)
    authApi.me()
      .then((profile) => setUser(profile))
      .catch(() => clearSession())
      .finally(() => setLoading(false));
  }, [clearSession]);

  const login = async (email: string, password: string): Promise<UserProfile> => {
    const res = await authApi.login({ email, password });
    tokenStore.setAccessToken(res.accessToken);
    tokenStore.setRefreshToken(res.refreshToken);
    const profile: UserProfile = {
      userId: res.userId,
      email: res.email,
      fullName: res.fullName,
      status: 'ACTIVE',
      roles: res.roles,
    };
    setUser(profile);
    return profile;
  };

  const register = async (email: string, password: string, fullName: string): Promise<UserProfile> => {
    const res = await authApi.register({ email, password, fullName });
    tokenStore.setAccessToken(res.accessToken);
    tokenStore.setRefreshToken(res.refreshToken);
    // Automatically provision Customer Service profile
    try {
      await customerApi.createProfile({ email: res.email, fullName: res.fullName });
    } catch {
      // Non-fatal if profile already exists
    }
    const profile: UserProfile = {
      userId: res.userId,
      email: res.email,
      fullName: res.fullName,
      status: 'ACTIVE',
      roles: res.roles,
    };
    setUser(profile);
    return profile;
  };

  const logout = async () => {
    const refresh = tokenStore.getRefreshToken();
    if (refresh) {
      try {
        await authApi.logout(refresh);
      } catch {
        // Ignore network errors during logout
      }
    }
    clearSession();
  };

  const isAdmin = !!user?.roles.some((r) => r === 'ADMIN' || r === 'ROLE_ADMIN');

  return (
    <AuthContext.Provider
      value={{
        user,
        isAuthenticated: !!user,
        isAdmin,
        loading,
        login,
        register,
        logout,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useAuth() {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used within AuthProvider');
  }
  return ctx;
}
