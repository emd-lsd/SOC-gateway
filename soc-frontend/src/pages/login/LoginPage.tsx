import { FormEvent, useState } from "react";
import { Shield } from "lucide-react";
import { Navigate, useLocation, useNavigate } from "react-router-dom";
import { useAuth } from "../../app/providers/AuthProvider";
import { describeError } from "../../shared/api/errors";

export function LoginPage() {
  const { user, login } = useAuth();
  const [username, setUsername] = useState("operator");
  const [password, setPassword] = useState("operator123");
  const [error, setError] = useState<string | null>(null);
  const [submitting, setSubmitting] = useState(false);
  const navigate = useNavigate();
  const location = useLocation();

  if (user) {
    return <Navigate to="/dashboard" replace />;
  }

  const from = (location.state as { from?: string } | null)?.from ?? "/dashboard";

  const onSubmit = async (event: FormEvent) => {
    event.preventDefault();
    setError(null);
    setSubmitting(true);
    try {
      await login(username.trim(), password);
      navigate(from, { replace: true });
    } catch (exception) {
      setError(describeError(exception));
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div className="login-page">
      <form className="login-panel" onSubmit={onSubmit}>
        <div className="login-brand">
          <Shield size={32} />
          <div>
            <h1>SOC Dashboard</h1>
            <p>Вход в центр мониторинга и реагирования Open Banking API</p>
          </div>
        </div>
        <label>
          Имя пользователя
          <input value={username} onChange={(event) => setUsername(event.target.value)} autoComplete="username" />
        </label>
        <label>
          Пароль
          <input type="password" value={password} onChange={(event) => setPassword(event.target.value)} autoComplete="current-password" />
        </label>
        {error && <div className="state-block error">{error}</div>}
        <button className="button button-primary" type="submit" disabled={submitting}>
          {submitting ? "Вход..." : "Войти"}
        </button>
        <p className="login-note">Локальные dev-учетки по умолчанию: admin/admin123 и operator/operator123. Их можно переопределить через переменные SOC_AUTH_*.</p>
      </form>
    </div>
  );
}
