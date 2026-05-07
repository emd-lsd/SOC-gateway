import { Navigate, Outlet, useLocation } from "react-router-dom";
import { useAuth, type UserRole } from "../../app/providers/AuthProvider";

export function AuthGuard() {
  const { user, initializing } = useAuth();
  const location = useLocation();
  if (initializing) {
    return null;
  }
  if (!user) {
    return <Navigate to="/login" replace state={{ from: location.pathname }} />;
  }
  return <Outlet />;
}

export function RoleGuard({ roles, children }: { roles: UserRole[]; children: JSX.Element }) {
  const { user } = useAuth();
  if (!user || !roles.includes(user.role)) {
    return <Navigate to="/dashboard" replace />;
  }
  return children;
}
