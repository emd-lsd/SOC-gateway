import { Link } from "react-router-dom";
import type { IncidentListItem } from "../../entities/incident/model";
import { formatDateTime, formatNumber } from "../../shared/lib/format";
import { riskLabel, statusLabel } from "../../shared/lib/risk";
import { EmptyBlock } from "../../shared/ui/StateBlocks";

export function IncidentTable({ incidents }: { incidents: IncidentListItem[] }) {
  if (incidents.length === 0) {
    return <EmptyBlock title="Инциденты пока не зарегистрированы" />;
  }

  return (
    <div className="table-wrap">
      <table>
        <thead>
          <tr>
            <th>Время</th>
            <th>TPP</th>
            <th>Риск</th>
            <th>Метрика</th>
            <th>Z-Score</th>
            <th>Значение окна</th>
            <th>Статус</th>
          </tr>
        </thead>
        <tbody>
          {incidents.map((incident) => (
            <tr key={incident.incidentId}>
              <td><Link to={`/incidents/${incident.incidentId}`}>{formatDateTime(incident.eventTimestamp)}</Link></td>
              <td className="mono accent">{incident.tppId}</td>
              <td><span className={`badge ${(incident.riskLevel ?? "").toLowerCase()}`}>{riskLabel(incident.riskLevel)}</span></td>
              <td>{incident.trippedMetric}</td>
              <td className={(incident.robustZScore ?? 0) >= 3.5 ? "critical-text" : "success-text"}>{formatNumber(incident.robustZScore)}</td>
              <td>{formatNumber(incident.currentWindowValue)}</td>
              <td><span className={`badge ${incident.status.toLowerCase()}`}>{statusLabel(incident.status)}</span></td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  );
}
