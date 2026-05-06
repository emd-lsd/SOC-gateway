import { Download, FileText } from "lucide-react";
import { useQuery } from "@tanstack/react-query";
import { getDashboardSummary } from "../../entities/incident/api";
import { queryKeys } from "../../shared/api/queryKeys";

export function ReportsPage() {
  const summaryQuery = useQuery({ queryKey: queryKeys.dashboardSummary, queryFn: getDashboardSummary });
  const summary = summaryQuery.data;

  return (
    <div className="page-stack">
      <section className="panel">
        <div className="panel-header">
          <div>
            <h2><FileText size={18} /> Отчеты</h2>
            <p>Сводка для демонстрационного SOC-отчета. Экспорт CSV запланирован в backend backlog.</p>
          </div>
          <button className="button button-muted" disabled><Download size={16} /> CSV позже</button>
        </div>
        <div className="report-grid">
          <div className="metric-card"><span>Всего инцидентов</span><strong>{summary?.totalIncidents ?? "..."}</strong></div>
          <div className="metric-card"><span>Активные</span><strong>{summary?.activeIncidents ?? "..."}</strong></div>
          <div className="metric-card"><span>Критические</span><strong>{summary?.criticalIncidents ?? "..."}</strong></div>
          <div className="metric-card"><span>Заблокированные TPP</span><strong>{summary?.blockedTpp ?? "..."}</strong></div>
        </div>
      </section>
    </div>
  );
}
