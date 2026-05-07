import { createContext, ReactNode, useContext, useEffect, useMemo, useState } from "react";
import { getCurrentUser, loginRequest } from "../../entities/auth/api";
import { clearAuthToken, getAuthToken, setAuthToken } from "../../entities/auth/session";
import type { CurrentUser, UserRole } from "../../entities/auth/model";

type AuthContextValue = {
  user: CurrentUser | null;
  initializing: boolean;
  login: (username: string, password: string) => Promise<void>;
  logout: () => void;
};

const AuthContext = createContext<AuthContextValue | null>(null);

export type { CurrentUser, UserRole };

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<CurrentUser | null>(null);
  const [initializing, setInitializing] = useState(Boolean(getAuthToken()));

  useEffect(() => {
    if (!getAuthToken()) {
      return;
    }
    getCurrentUser()
      .then(setUser)
      .catch(() => {
        clearAuthToken();
        setUser(null);
      })
      .finally(() => setInitializing(false));
  }, []);

  const value = useMemo<AuthContextValue>(() => ({
    user,
    initializing,
    login: async (username, password) => {
      const response = await loginRequest(username, password);
      setAuthToken(response.token);
      setUser(response.user);
    },
    logout: () => {
      clearAuthToken();
      setUser(null);
    }
  }), [initializing, user]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error("useAuth must be used inside AuthProvider");
  }
  return context;
}
