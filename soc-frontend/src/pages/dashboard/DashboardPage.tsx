import { Activity, AlertTriangle, ShieldCheck, Users } from "lucide-react";
import { useQuery } from "@tanstack/react-query";
import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from "recharts";
import { getDashboardSummary, getIncidents } from "../../entities/incident/api";
import { queryKeys } from "../../shared/api/queryKeys";
import { describeError } from "../../shared/api/errors";
import { ErrorBlock, LoadingBlock } from "../../shared/ui/StateBlocks";
import { formatDateTime, formatNumber } from "../../shared/lib/format";
import { IncidentTable } from "../../widgets/incident-table/IncidentTable";

export function DashboardPage() {
  const summaryQuery = useQuery({ queryKey: queryKeys.dashboardSummary, queryFn: getDashboardSummary });
  const incidentsQuery = useQuery({ queryKey: queryKeys.incidents(0, 8), queryFn: () => getIncidents(0, 8) });

  if (summaryQuery.isLoading || incidentsQuery.isLoading) {
    return <LoadingBlock />;
  }
  if (summaryQuery.isError || incidentsQuery.isError) {
    return <ErrorBlock detail={describeError(summaryQuery.error ?? incidentsQuery.error)} />;
  }

  const summary = summaryQuery.data!;
  const incidents = incidentsQuery.data!.content;
  const chartData = incidents
    .slice()
    .reverse()
    .map((incident) => ({
      time: new Date(incident.eventTimestamp).toLocaleTimeString("ru-RU", { hour: "2-digit", minute: "2-digit" }),
      value: incident.currentWindowValue ?? 0,
      critical: (incident.robustZScore ?? 0) >= 3.5
    }));

  return (
    <div className="page-stack">
      <section className="kpi-grid">
        <KpiCard title="Всего инцидентов" value={summary.totalIncidents} icon={<Activity />} hint="Все зарегистрированные события" />
        <KpiCard title="Активные инциденты" value={summary.activeIncidents} icon={<AlertTriangle />} hint="Требуют внимания SOC" tone="warning" />
        <KpiCard title="Критические вердикты" value={summary.criticalIncidents} icon={<ShieldCheck />} hint="AI/rule-based CRITICAL" tone="critical" />
        <KpiCard title="Заблокированные TPP" value={summary.blockedTpp} icon={<Users />} hint={`Последний: ${formatDateTime(summary.lastIncidentAt)}`} tone="success" />
      </section>

      <section className="panel">
        <div className="panel-header">
          <div>
            <h2>Динамика инцидентов безопасности</h2>
            <p>Последние срабатывания потоковой аналитики Flink</p>
          </div>
        </div>
        <div className="chart-box">
          <ResponsiveContainer width="100%" height={280}>
            <BarChart data={chartData}>
              <CartesianGrid stroke="var(--color-border)" vertical={false} />
              <XAxis dataKey="time" stroke="var(--color-text-muted)" />
              <YAxis stroke="var(--color-text-muted)" />
              <Tooltip contentStyle={{ background: "var(--color-surface)", border: "1px solid var(--color-border)" }} />
              <Bar dataKey="value" fill="var(--color-accent)" radius={[6, 6, 0, 0]} />
            </BarChart>
          </ResponsiveContainer>
        </div>
      </section>

      <section className="panel">
        <div className="panel-header">
          <div>
            <h2>Последние инциденты</h2>
            <p>Данные загружаются из SOC Decision Engine</p>
          </div>
        </div>
        <IncidentTable incidents={incidents} />
      </section>
    </div>
  );
}

function KpiCard({ title, value, hint, icon, tone }: { title: string; value: number; hint: string; icon: JSX.Element; tone?: string }) {
  return (
    <div className={`kpi-card ${tone ?? ""}`}>
      <div className="kpi-top">
        <span>{title}</span>
        {icon}
      </div>
      <strong>{formatNumber(value, 0)}</strong>
      <p>{hint}</p>
    </div>
  );
}
