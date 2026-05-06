import { useMemo, useState } from "react";
import { useQuery } from "@tanstack/react-query";
import { Search } from "lucide-react";
import { getIncidents } from "../../entities/incident/api";
import { queryKeys } from "../../shared/api/queryKeys";
import { ErrorBlock, LoadingBlock } from "../../shared/ui/StateBlocks";
import { IncidentTable } from "../../widgets/incident-table/IncidentTable";

export function IncidentsPage() {
  const [search, setSearch] = useState("");
  const incidentsQuery = useQuery({ queryKey: queryKeys.incidents(0, 50), queryFn: () => getIncidents(0, 50) });

  const filtered = useMemo(() => {
    const items = incidentsQuery.data?.content ?? [];
    const value = search.trim().toLowerCase();
    if (!value) {
      return items;
    }
    return items.filter((incident) =>
      incident.incidentId.toLowerCase().includes(value) || incident.tppId.toLowerCase().includes(value)
    );
  }, [incidentsQuery.data, search]);

  if (incidentsQuery.isLoading) {
    return <LoadingBlock />;
  }
  if (incidentsQuery.isError) {
    return <ErrorBlock />;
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
      <IncidentTable incidents={filtered} />
    </section>
  );
}
