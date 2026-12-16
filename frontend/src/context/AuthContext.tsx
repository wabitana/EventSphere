import { createContext, useCallback, useContext, useEffect, useState, type ReactNode } from 'react';
import axios from 'axios';
import { useQueryClient } from '@tanstack/react-query';
import { apiClient, tokenStorage } from '../lib/apiClient';
import type { ApiResponse, AuthTokensResponse, UserRole, UserSummary } from '../types/api';

const API_BASE_URL = import.meta.env.VITE_API_BASE_URL || '/api/v1';

interface AuthContextValue {
  user: UserSummary | null;
  isLoading: boolean;
  isLoggingOut: boolean;
  isAuthenticated: boolean;
  login: (email: string, password: string) => Promise<AuthTokensResponse>;
  verifyTwoFactor: (challengeToken: string, code: string) => Promise<UserSummary>;
  logout: () => Promise<void>;
  refreshProfile: () => Promise<void>;
  hasRole: (...roles: UserRole[]) => boolean;
}

const AuthContext = createContext<AuthContextValue | undefined>(undefined);

export function AuthProvider({ children }: { children: ReactNode }) {
  const queryClient = useQueryClient();
  const [user, setUser] = useState<UserSummary | null>(null);
  const [isLoading, setIsLoading] = useState<boolean>(true);
  const [isLoggingOut, setIsLoggingOut] = useState<boolean>(false);

  const refreshProfile = useCallback(async () => {
    const token = tokenStorage.getAccessToken();
    if (!token) {
      setUser(null);
      setIsLoading(false);
      return;
    }
    try {
      const res = await apiClient.get<ApiResponse<UserSummary>>('/users/me');
      setUser(res.data.data);
    } catch {
      tokenStorage.clear();
      setUser(null);
    } finally {
      setIsLoading(false);
    }
  }, []);

  useEffect(() => {
    void refreshProfile();

    const handleSessionExpired = () => {
      tokenStorage.clear();
      queryClient.clear();
      setUser(null);
    };

    const handleStorageChange = (e: StorageEvent) => {
      if (e.key === 'eventsphere.access_token' && !e.newValue) {
        queryClient.clear();
        setUser(null);
      }
    };

    window.addEventListener('eventsphere:session-expired', handleSessionExpired);
    window.addEventListener('storage', handleStorageChange);
    return () => {
      window.removeEventListener('eventsphere:session-expired', handleSessionExpired);
      window.removeEventListener('storage', handleStorageChange);
    };
  }, [refreshProfile, queryClient]);

  const login = useCallback(
    async (email: string, password: string) => {
      const res = await apiClient.post<ApiResponse<AuthTokensResponse>>('/auth/login', { email, password });
      const data = res.data.data;
      if (!data.twoFactorRequired && data.accessToken && data.refreshToken && data.user) {
        setIsLoggingOut(false);
        queryClient.clear();
        tokenStorage.setTokens(data.accessToken, data.refreshToken);
        setUser(data.user);
      }
      return data;
    },
    [queryClient]
  );

  const verifyTwoFactor = useCallback(
    async (challengeToken: string, code: string) => {
      const res = await apiClient.post<ApiResponse<AuthTokensResponse>>('/auth/verify-2fa', {
        challengeToken,
        code,
      });
      const data = res.data.data;
      if (data.accessToken && data.refreshToken && data.user) {
        setIsLoggingOut(false);
        queryClient.clear();
        tokenStorage.setTokens(data.accessToken, data.refreshToken);
        setUser(data.user);
        return data.user;
      }
      throw new Error('Invalid two-factor authentication response');
    },
    [queryClient]
  );

  const logout = useCallback(async () => {
    const refreshToken = tokenStorage.getRefreshToken();
    setIsLoggingOut(true);
    tokenStorage.clear();
    queryClient.clear();
    setUser(null);
    try {
      if (refreshToken) {
        await axios.post(`${API_BASE_URL}/auth/logout`, { refreshToken });
      }
    } catch {
      // Local credentials and query cache are already wiped even if refresh token was expired
    } finally {
      setTimeout(() => setIsLoggingOut(false), 150);
    }
  }, [queryClient]);

  const hasRole = useCallback(
    (...roles: UserRole[]) => (user ? roles.includes(user.role) : false),
    [user]
  );

  return (
    <AuthContext.Provider
      value={{
        user,
        isLoading,
        isLoggingOut,
        isAuthenticated: Boolean(user),
        login,
        verifyTwoFactor,
        logout,
        refreshProfile,
        hasRole,
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

export function useOptionalAuth(): AuthContextValue | null {
  return useContext(AuthContext) ?? null;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth must be used inside AuthProvider');
  }
  return ctx;
}
