import { useState } from "react";
import { Activity, AlertTriangle, ShieldCheck, Users } from "lucide-react";
import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { Bar, BarChart, CartesianGrid, ResponsiveContainer, Tooltip, XAxis, YAxis } from "recharts";
import { getDashboardSummary, getDashboardTimeseries, getIncidents } from "../../entities/incident/api";
import type { DashboardMetric, DashboardPeriod } from "../../entities/incident/model";
import { queryKeys } from "../../shared/api/queryKeys";
import { describeError } from "../../shared/api/errors";
import { ErrorBlock, LoadingBlock } from "../../shared/ui/StateBlocks";
import { formatDateTime, formatNumber } from "../../shared/lib/format";
import { IncidentTable } from "../../widgets/incident-table/IncidentTable";

const metricOptions: Array<{ value: DashboardMetric; label: string }> = [
  { value: "incidents_count", label: "Все инциденты" },
  { value: "critical_incidents_count", label: "Критические инциденты" },
  { value: "blocked_tpp_count", label: "Заблокированные TPP" }
];

const periodOptions: Array<{ value: DashboardPeriod; label: string }> = [
  { value: "1h", label: "1 час" },
  { value: "24h", label: "24 часа" },
  { value: "7d", label: "7 дней" },
  { value: "30d", label: "30 дней" }
];

export function DashboardPage() {
  const [metric, setMetric] = useState<DashboardMetric>("incidents_count");
  const [period, setPeriod] = useState<DashboardPeriod>("24h");
  const recentQuery = { page: 0, size: 8, sort: "createdAt" as const, direction: "desc" as const };

  const summaryQuery = useQuery({ queryKey: queryKeys.dashboardSummary, queryFn: getDashboardSummary });
  const timeseriesQuery = useQuery({
    queryKey: queryKeys.dashboardTimeseries(metric, period),
    queryFn: () => getDashboardTimeseries(metric, period),
    placeholderData: keepPreviousData
  });
  const incidentsQuery = useQuery({ queryKey: queryKeys.incidents(recentQuery), queryFn: () => getIncidents(recentQuery) });

  if (summaryQuery.isLoading || timeseriesQuery.isLoading || incidentsQuery.isLoading) {
    return <LoadingBlock />;
  }
  if (summaryQuery.isError || timeseriesQuery.isError || incidentsQuery.isError) {
    return <ErrorBlock detail={describeError(summaryQuery.error ?? timeseriesQuery.error ?? incidentsQuery.error)} />;
  }

  const summary = summaryQuery.data!;
  const incidents = incidentsQuery.data!.content;
  const chartData = timeseriesQuery.data!.points.map((point) => ({
    time: formatBucketLabel(point.bucketStart, period),
    value: point.value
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
            <p>Агрегация событий SOC по выбранной метрике и периоду</p>
          </div>
          <div className="control-row compact">
            <label>
              Метрика
              <select value={metric} onChange={(event) => setMetric(event.target.value as DashboardMetric)}>
                {metricOptions.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
              </select>
            </label>
            <label>
              Период
              <select value={period} onChange={(event) => setPeriod(event.target.value as DashboardPeriod)}>
                {periodOptions.map((option) => <option key={option.value} value={option.value}>{option.label}</option>)}
              </select>
            </label>
          </div>
        </div>
        <div className="chart-box">
          <ResponsiveContainer width="100%" height={280}>
            <BarChart data={chartData}>
              <CartesianGrid stroke="var(--color-border)" vertical={false} />
              <XAxis dataKey="time" stroke="var(--color-text-muted)" />
              <YAxis stroke="var(--color-text-muted)" allowDecimals={false} />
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

function formatBucketLabel(value: string, period: DashboardPeriod) {
  const date = new Date(value);
  if (period === "7d" || period === "30d") {
    return date.toLocaleDateString("ru-RU", { day: "2-digit", month: "2-digit" });
  }
  return date.toLocaleTimeString("ru-RU", { hour: "2-digit", minute: "2-digit" });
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
