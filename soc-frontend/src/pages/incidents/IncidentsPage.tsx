import { useMemo, useState } from "react";
import { keepPreviousData, useQuery } from "@tanstack/react-query";
import { Search } from "lucide-react";
import { getIncidents } from "../../entities/incident/api";
import type { IncidentQuery, IncidentStatus, RiskLevel } from "../../entities/incident/model";
import { queryKeys } from "../../shared/api/queryKeys";
import { describeError } from "../../shared/api/errors";
import { ErrorBlock, LoadingBlock } from "../../shared/ui/StateBlocks";
import { IncidentTable } from "../../widgets/incident-table/IncidentTable";

const statuses: Array<{ value: IncidentStatus; label: string }> = [
  { value: "RECEIVED", label: "Получен" },
  { value: "VERDICT_READY", label: "Вердикт готов" },
  { value: "RESPONSE_PROPOSED", label: "Ожидает подтверждения" },
  { value: "BLOCKED", label: "Заблокирован" },
  { value: "FALSE_POSITIVE", label: "Ложное срабатывание" },
  { value: "RESOLVED", label: "Закрыт" },
  { value: "LLM_FAILED", label: "Ошибка LLM" }
];

const riskLevels: Array<{ value: RiskLevel; label: string }> = [
  { value: "LOW", label: "Низкий" },
  { value: "MEDIUM", label: "Средний" },
  { value: "HIGH", label: "Высокий" },
  { value: "CRITICAL", label: "Критический" }
];

export function IncidentsPage() {
  const [search, setSearch] = useState("");
  const [status, setStatus] = useState<IncidentStatus | "">("");
  const [riskLevel, setRiskLevel] = useState<RiskLevel | "">("");
  const [tppId, setTppId] = useState("");
  const [from, setFrom] = useState("");
  const [to, setTo] = useState("");
  const [sort, setSort] = useState<IncidentQuery["sort"]>("createdAt");
  const [direction, setDirection] = useState<IncidentQuery["direction"]>("desc");

  const query = useMemo<IncidentQuery>(() => ({
    page: 0,
    size: 50,
    search,
    status,
    riskLevel,
    tppId,
    from: toIsoFromLocal(from),
    to: toIsoFromLocal(to),
    sort,
    direction
  }), [direction, from, riskLevel, search, sort, status, to, tppId]);

  const incidentsQuery = useQuery({
    queryKey: queryKeys.incidents(query),
    queryFn: () => getIncidents(query),
    placeholderData: keepPreviousData
  });

  if (incidentsQuery.isLoading && !incidentsQuery.data) {
    return <LoadingBlock />;
  }
  if (incidentsQuery.isError) {
    return <ErrorBlock detail={describeError(incidentsQuery.error)} />;
  }

  return (
    <section className="panel">
      <div className="panel-header">
        <div>
          <h2>Инциденты</h2>
          <p>История детекции и решений SOC Decision Engine</p>
        </div>
        <label className="search-box">
          <Search size={16} />
          <input placeholder="Поиск по incidentId или TPP" value={search} onChange={(event) => setSearch(event.target.value)} />
        </label>
      </div>

      <div className="filter-grid">
        <label>
          Статус
          <select value={status} onChange={(event) => setStatus(event.target.value as IncidentStatus | "")}>
            <option value="">Все статусы</option>
            {statuses.map((item) => <option key={item.value} value={item.value}>{item.label}</option>)}
          </select>
        </label>
        <label>
          Риск
          <select value={riskLevel} onChange={(event) => setRiskLevel(event.target.value as RiskLevel | "")}>
            <option value="">Все уровни</option>
            {riskLevels.map((item) => <option key={item.value} value={item.value}>{item.label}</option>)}
          </select>
        </label>
        <label>
          TPP
          <input placeholder="client_A" value={tppId} onChange={(event) => setTppId(event.target.value)} />
        </label>
        <label>
          С
          <input type="datetime-local" value={from} onChange={(event) => setFrom(event.target.value)} />
        </label>
        <label>
          По
          <input type="datetime-local" value={to} onChange={(event) => setTo(event.target.value)} />
        </label>
        <label>
          Сортировка
          <select value={sort} onChange={(event) => setSort(event.target.value as IncidentQuery["sort"])}>
            <option value="createdAt">Создание записи</option>
            <option value="eventTimestamp">Время события</option>
            <option value="status">Статус</option>
            <option value="tppId">TPP</option>
            <option value="riskLevel">Риск</option>
          </select>
        </label>
        <label>
          Направление
          <select value={direction} onChange={(event) => setDirection(event.target.value as IncidentQuery["direction"])}>
            <option value="desc">По убыванию</option>
            <option value="asc">По возрастанию</option>
          </select>
        </label>
      </div>

      <IncidentTable incidents={incidentsQuery.data?.content ?? []} />
    </section>
  );
}

function toIsoFromLocal(value: string) {
  if (!value) {
    return undefined;
  }
  return new Date(value).toISOString();
}
