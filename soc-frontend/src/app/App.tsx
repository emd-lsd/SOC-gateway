import { Navigate, RouterProvider, createBrowserRouter } from "react-router-dom";
import { AppQueryProvider } from "./providers/QueryProvider";
import { AuthProvider } from "./providers/AuthProvider";
import { ThemeProvider } from "./providers/ThemeProvider";
import { AuthGuard, RoleGuard } from "../features/auth/RoleGuard";
import { AppShell } from "../widgets/app-shell/AppShell";
import { LoginPage } from "../pages/login/LoginPage";
import { DashboardPage } from "../pages/dashboard/DashboardPage";
import { IncidentsPage } from "../pages/incidents/IncidentsPage";
import { IncidentDetailsPage } from "../pages/incidents/IncidentDetailsPage";
import { TppClientsPage } from "../pages/tpp/TppClientsPage";
import { ReportsPage } from "../pages/reports/ReportsPage";
import { SettingsPage } from "../pages/settings/SettingsPage";

const router = createBrowserRouter([
  { path: "/login", element: <LoginPage /> },
  {
    element: <AuthGuard />,
    children: [
      {
        element: <AppShell />,
        children: [
          { path: "/", element: <Navigate to="/dashboard" replace /> },
          { path: "/dashboard", element: <DashboardPage /> },
          { path: "/incidents", element: <IncidentsPage /> },
          { path: "/incidents/:incidentId", element: <IncidentDetailsPage /> },
          { path: "/tpp-clients", element: <TppClientsPage /> },
          { path: "/reports", element: <ReportsPage /> },
          { path: "/settings", element: <RoleGuard roles={["ADMIN"]}><SettingsPage /></RoleGuard> }
        ]
      }
    ]
  },
  { path: "*", element: <Navigate to="/dashboard" replace /> }
]);

export function App() {
  return (
    <ThemeProvider>
      <AuthProvider>
        <AppQueryProvider>
          <RouterProvider router={router} />
        </AppQueryProvider>
      </AuthProvider>
    </ThemeProvider>
  );
}
