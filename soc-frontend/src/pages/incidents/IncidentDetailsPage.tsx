import { useQuery } from "@tanstack/react-query";
import { ArrowLeft, Bot, Database, ShieldAlert } from "lucide-react";
import { Link, useParams } from "react-router-dom";
import { getIncident } from "../../entities/incident/api";
import { IncidentActions } from "../../features/incident-actions/IncidentActions";
import { describeError } from "../../shared/api/errors";
import { queryKeys } from "../../shared/api/queryKeys";
import { formatDateTime, formatNumber } from "../../shared/lib/format";
import { riskLabel, statusLabel } from "../../shared/lib/risk";
import { ErrorBlock, LoadingBlock } from "../../shared/ui/StateBlocks";

export function IncidentDetailsPage() {
  const { incidentId } = useParams();
  const incidentQuery = useQuery({
    queryKey: queryKeys.incident(incidentId ?? ""),
    queryFn: () => getIncident(incidentId!),
    enabled: Boolean(incidentId)
  });

  if (incidentQuery.isLoading) {
    return <LoadingBlock />;
  }
  if (incidentQuery.isError || !incidentQuery.data) {
    return <ErrorBlock detail={describeError(incidentQuery.error)} />;
  }

  const details = incidentQuery.data;
  const incident = details.incident;
  const verdict = details.verdict;
  const response = details.response;

  return (
    <div className="page-stack">
      <div className="details-header">
        <Link className="button button-muted" to="/incidents"><ArrowLeft size={16} /> Назад к инцидентам</Link>
        <span className={`badge ${incident.status.toLowerCase()}`}>{statusLabel(incident.status)}</span>
        <h2>{incident.incidentId}</h2>
      </div>

      <div className="split-layout">
        <section className="panel">
          <div className="panel-header">
            <div>
              <h2><Database size={18} /> Технические данные</h2>
              <p>Контекст, рассчитанный Flink anomaly detector</p>
            </div>
          </div>

          <div className="metric-grid">
            <Metric label="TPP" value={incident.tppId} mono />
            <Metric label="Время события" value={formatDateTime(incident.eventTimestamp)} />
            <Metric label="Метрика" value={incident.trippedMetric} />
            <Metric label="Robust Z-Score" value={formatNumber(incident.robustZScore)} critical={(incident.robustZScore ?? 0) >= 3.5} />
            <Metric label="Текущее окно" value={formatNumber(incident.currentWindowValue)} />
            <Metric label="Baseline median" value={formatNumber(incident.baselineMedian)} />
            <Metric label="Baseline MAD" value={formatNumber(incident.baselineMad)} />
            <Metric label="Порог" value={formatNumber(incident.threshold)} />
          </div>

          <div className="json-card">
            <div className="muted">Raw incident JSON</div>
            <pre>{JSON.stringify(incident.rawIncident, null, 2)}</pre>
          </div>
        </section>

        <section className="panel">
          <div className="panel-header">
            <div>
              <h2><Bot size={18} /> AI verdict</h2>
              <p>{verdict ? `${verdict.provider} / ${verdict.model}` : "Вердикт еще не сформирован"}</p>
            </div>
            {verdict && <span className="badge critical">{riskLabel(verdict.riskLevel)}</span>}
          </div>

          {verdict ? (
            <>
              <div className="verdict-box">
                <div>
                  <span>Уверенность</span>
                  <strong>{Math.round(verdict.confidenceScore * 100)}%</strong>
                </div>
                <div className="progress"><span style={{ width: `${Math.round(verdict.confidenceScore * 100)}%` }} /></div>
              </div>
              <div className="reasoning">
                <ShieldAlert size={18} />
                <p>{verdict.reasoningSummary ?? verdict.reasoningText ?? "Описание причины отсутствует."}</p>
              </div>
            </>
          ) : (
            <div className="state-block">Вердикт пока отсутствует</div>
          )}

          <div className="response-card">
            <h3>Реакция системы</h3>
            {response ? (
              <dl>
                <dt>Действие</dt><dd>{response.actionTaken}</dd>
                <dt>Статус</dt><dd>{response.status}</dd>
                <dt>Источник</dt><dd>{response.source}</dd>
                <dt>Redis key</dt><dd className="mono">{response.redisKey ?? "нет данных"}</dd>
                <dt>Истекает</dt><dd>{formatDateTime(response.expiresAt)}</dd>
              </dl>
            ) : (
              <p className="muted">Автоматическая реакция не создана.</p>
            )}
          </div>

          <IncidentActions details={details} />
        </section>
      </div>
    </div>
  );
}

function Metric({ label, value, mono, critical }: { label: string; value: string; mono?: boolean; critical?: boolean }) {
  return (
    <div className="metric-card">
      <span>{label}</span>
      <strong className={`${mono ? "mono" : ""} ${critical ? "critical-text" : ""}`}>{value}</strong>
    </div>
  );
}
