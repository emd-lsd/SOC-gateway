import { useQuery } from "@tanstack/react-query";
import { Settings } from "lucide-react";
import { getRuntimeSettings } from "../../entities/settings/api";
import { useAuth } from "../../app/providers/AuthProvider";
import { describeError } from "../../shared/api/errors";
import { queryKeys } from "../../shared/api/queryKeys";
import { ErrorBlock, LoadingBlock } from "../../shared/ui/StateBlocks";

export function SettingsPage() {
  const { user } = useAuth();
  const settingsQuery = useQuery({ queryKey: queryKeys.runtimeSettings, queryFn: getRuntimeSettings });

  if (settingsQuery.isLoading) {
    return <LoadingBlock />;
  }
  if (settingsQuery.isError) {
    return <ErrorBlock detail={describeError(settingsQuery.error)} />;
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
            <p>Текущие runtime-параметры SOC Decision Engine. На этом этапе значения отображаются read-only, изменение будет добавлено отдельным backend API.</p>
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
            <p>Mock-auth до подключения backend-аутентификации</p>
          </div>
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
}
