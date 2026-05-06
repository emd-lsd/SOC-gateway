import { createContext, ReactNode, useContext, useMemo, useState } from "react";

export type UserRole = "ADMIN" | "OPERATOR";

export type CurrentUser = {
  username: string;
  role: UserRole;
};

type AuthContextValue = {
  user: CurrentUser | null;
  login: (username: string, role: UserRole) => void;
  logout: () => void;
};

const STORAGE_KEY = "soc-current-user";
const AuthContext = createContext<AuthContextValue | null>(null);

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<CurrentUser | null>(() => {
    const raw = localStorage.getItem(STORAGE_KEY);
    return raw ? (JSON.parse(raw) as CurrentUser) : null;
  });

  const value = useMemo<AuthContextValue>(() => ({
    user,
    login: (username, role) => {
      const nextUser = { username, role };
      localStorage.setItem(STORAGE_KEY, JSON.stringify(nextUser));
      setUser(nextUser);
    },
    logout: () => {
      localStorage.removeItem(STORAGE_KEY);
      setUser(null);
    }
  }), [user]);

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth() {
  const context = useContext(AuthContext);
  if (!context) {
    throw new Error("useAuth must be used inside AuthProvider");
  }
  return context;
}
