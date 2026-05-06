import { FormEvent, useState } from "react";
import { Shield } from "lucide-react";
import { Navigate, useLocation, useNavigate } from "react-router-dom";
import { useAuth, type UserRole } from "../../app/providers/AuthProvider";

export function LoginPage() {
  const { user, login } = useAuth();
  const [username, setUsername] = useState("soc_operator");
  const [role, setRole] = useState<UserRole>("OPERATOR");
  const navigate = useNavigate();
  const location = useLocation();

  if (user) {
    return <Navigate to="/dashboard" replace />;
  }

  const from = (location.state as { from?: string } | null)?.from ?? "/dashboard";

  const onSubmit = (event: FormEvent) => {
    event.preventDefault();
    login(username.trim() || "soc_operator", role);
    navigate(from, { replace: true });
  };

  return (
    <div className="login-page">
      <form className="login-panel" onSubmit={onSubmit}>
        <div className="login-brand">
          <Shield size={32} />
          <div>
            <h1>SOC Dashboard</h1>
            <p>Вход в центр реагирования Open Banking API</p>
          </div>
        </div>
        <label>
          Имя пользователя
          <input value={username} onChange={(event) => setUsername(event.target.value)} />
        </label>
        <label>
          Роль
          <select value={role} onChange={(event) => setRole(event.target.value as UserRole)}>
            <option value="OPERATOR">Оператор SOC</option>
            <option value="ADMIN">Администратор</option>
          </select>
        </label>
        <button className="button button-primary" type="submit">Войти</button>
        <p className="login-note">На текущем этапе используется mock-auth. Страница подготовлена под будущую backend-аутентификацию.</p>
      </form>
    </div>
  );
}
