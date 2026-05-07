import { FormEvent, useState } from "react";
import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { Settings, UserPlus } from "lucide-react";
import { getRuntimeSettings } from "../../entities/settings/api";
import { createUser, getUsers } from "../../entities/auth/api";
import type { UserRole } from "../../entities/auth/model";
import { useAuth } from "../../app/providers/AuthProvider";
import { describeError } from "../../shared/api/errors";
import { queryKeys } from "../../shared/api/queryKeys";
import { ErrorBlock, LoadingBlock } from "../../shared/ui/StateBlocks";

export function SettingsPage() {
  const { user } = useAuth();
  const queryClient = useQueryClient();
  const [newUsername, setNewUsername] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [newRole, setNewRole] = useState<UserRole>("OPERATOR");
  const settingsQuery = useQuery({ queryKey: queryKeys.runtimeSettings, queryFn: getRuntimeSettings });
  const usersQuery = useQuery({ queryKey: queryKeys.users, queryFn: getUsers });
  const createUserMutation = useMutation({
    mutationFn: () => createUser({ username: newUsername, password: newPassword, role: newRole }),
    onSuccess: async () => {
      setNewUsername("");
      setNewPassword("");
      await queryClient.invalidateQueries({ queryKey: queryKeys.users });
    }
  });

  if (settingsQuery.isLoading || usersQuery.isLoading) {
    return <LoadingBlock />;
  }
  if (settingsQuery.isError || usersQuery.isError) {
    return <ErrorBlock detail={describeError(settingsQuery.error ?? usersQuery.error)} />;
  }

  const settings = settingsQuery.data!.items;
  const groups = new Map<string, typeof settings>();
  settings.forEach((item) => {
    groups.set(item.group, [...(groups.get(item.group) ?? []), item]);
  });

  return (
    <div className="page-stack">
      <section className="panel">
        <div className="panel-header">
          <div>
            <h2><Settings size={18} /> Администрирование</h2>
            <p>Runtime-параметры SOC Decision Engine и управление пользователями системы.</p>
          </div>
        </div>

        <div className="settings-grid">
          <div className="metric-card">
            <span>Текущий пользователь</span>
            <strong>{user?.username}</strong>
            <p>{user?.role === "ADMIN" ? "Администратор" : "Оператор"}</p>
          </div>
          <div className="metric-card">
            <span>Права доступа</span>
            <strong>{user?.role}</strong>
            <p>Роль подтверждена backend-аутентификацией</p>
          </div>
        </div>
      </section>

      <section className="panel">
        <div className="panel-header">
          <div>
            <h2><UserPlus size={18} /> Пользователи SOC</h2>
            <p>Администратор может создавать новых операторов и администраторов для входа во фронт.</p>
          </div>
        </div>
        <div className="split-layout admin-users-layout">
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Пользователь</th>
                  <th>Роль</th>
                  <th>Создан</th>
                </tr>
              </thead>
              <tbody>
                {usersQuery.data!.map((item) => (
                  <tr key={item.id}>
                    <td className="mono accent">{item.username}</td>
                    <td><span className={`badge ${item.role.toLowerCase()}`}>{item.role}</span></td>
                    <td>{new Date(item.createdAt).toLocaleString("ru-RU")}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
          <form className="action-stack" onSubmit={onCreateUser}>
            <label>
              Имя пользователя
              <input value={newUsername} onChange={(event) => setNewUsername(event.target.value)} minLength={3} required />
            </label>
            <label>
              Пароль
              <input type="password" value={newPassword} onChange={(event) => setNewPassword(event.target.value)} minLength={6} required />
            </label>
            <label>
              Роль
              <select value={newRole} onChange={(event) => setNewRole(event.target.value as UserRole)}>
                <option value="OPERATOR">Оператор</option>
                <option value="ADMIN">Администратор</option>
              </select>
            </label>
            {createUserMutation.isError && <div className="state-block error">{describeError(createUserMutation.error)}</div>}
            <button className="button button-primary" type="submit" disabled={createUserMutation.isPending}>
              {createUserMutation.isPending ? "Создание..." : "Создать пользователя"}
            </button>
          </form>
        </div>
      </section>

      {[...groups.entries()].map(([group, items]) => (
        <section className="panel" key={group}>
          <div className="panel-header">
            <div>
              <h2>{group}</h2>
              <p>Значения прочитаны из конфигурации запущенного soc-decision-engine</p>
            </div>
          </div>
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Параметр</th>
                  <th>Текущее значение</th>
                  <th>Источник</th>
                  <th>Статус</th>
                  <th>Комментарий</th>
                </tr>
              </thead>
              <tbody>
                {items.map((item) => (
                  <tr key={`${item.group}-${item.source}`}>
                    <td>{item.name}</td>
                    <td className="mono accent">{item.value}</td>
                    <td className="mono">{item.source}</td>
                    <td><span className={`badge ${item.editable ? "manual_review" : "resolved"}`}>{item.editable ? "Editable" : "Read-only"}</span></td>
                    <td>{item.note ?? "нет данных"}</td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </section>
      ))}
    </div>
  );

  function onCreateUser(event: FormEvent) {
    event.preventDefault();
    createUserMutation.mutate();
  }
}
