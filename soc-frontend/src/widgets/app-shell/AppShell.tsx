import { Activity, AlertTriangle, BarChart3, LogOut, Moon, Settings, Shield, Sun, Users } from "lucide-react";
import { NavLink, Outlet } from "react-router-dom";
import { useAuth } from "../../app/providers/AuthProvider";
import { useTheme } from "../../app/providers/ThemeProvider";
import { useIncidentSocket } from "../../features/incident-notifications/useIncidentSocket";
import { riskLabel } from "../../shared/lib/risk";

const navItems = [
  { to: "/dashboard", label: "Дашборд", icon: Activity },
  { to: "/incidents", label: "Инциденты", icon: AlertTriangle },
  { to: "/tpp-clients", label: "TPP клиенты", icon: Shield },
  { to: "/reports", label: "Отчеты", icon: BarChart3 },
  { to: "/settings", label: "Администрирование", icon: Settings, adminOnly: true }
];

export function AppShell() {
  const { user, logout } = useAuth();
  const { theme, toggleTheme } = useTheme();
  const { connected, lastNotification, clearNotification } = useIncidentSocket(Boolean(user));

  return (
    <div className="app-shell">
      <aside className="sidebar">
        <div className="brand">
          <Shield className="brand-icon" />
          <div>
            <div className="brand-title">SOC Dashboard</div>
            <div className="brand-subtitle">Защита Open Banking API</div>
          </div>
        </div>

        <nav className="sidebar-nav">
          {navItems
            .filter((item) => !item.adminOnly || user?.role === "ADMIN")
            .map((item) => (
              <NavLink key={item.to} to={item.to} className={({ isActive }) => isActive ? "nav-item active" : "nav-item"}>
                <item.icon size={18} />
                <span>{item.label}</span>
              </NavLink>
            ))}
        </nav>

        <div className="system-card">
          <div className="muted">Состояние системы</div>
          <div className="health-line">
            <span className={connected ? "status-dot success" : "status-dot warning"} />
            <span>{connected ? "Оперативный контур активен" : "WS ожидает подключение"}</span>
          </div>
        </div>
      </aside>

      <main className="main-area">
        <header className="topbar">
          <div>
            <div className="page-eyebrow">Центр мониторинга и реагирования</div>
            <h1>Мониторинг Open Banking API</h1>
          </div>
          <div className="topbar-actions">
            <button className="icon-button" onClick={toggleTheme} title="Переключить тему">
              {theme === "dark" ? <Sun size={18} /> : <Moon size={18} />}
            </button>
            <div className="user-pill">
              <Users size={16} />
              <span>{user?.username}</span>
              <strong>{user?.role === "ADMIN" ? "Администратор" : "Оператор"}</strong>
            </div>
            <button className="icon-button" onClick={logout} title="Выйти">
              <LogOut size={18} />
            </button>
          </div>
        </header>

        {lastNotification && (
          <button className="toast" onClick={clearNotification}>
            <strong>Новый инцидент: {riskLabel(lastNotification.riskLevel)}</strong>
            <span>{lastNotification.tppId} {"->"} {lastNotification.recommendedAction}</span>
          </button>
        )}

        <div className="content">
          <Outlet />
        </div>
      </main>
    </div>
  );
}
