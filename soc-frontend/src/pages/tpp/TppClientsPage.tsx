import { useMutation, useQuery, useQueryClient } from "@tanstack/react-query";
import { getTppClients, unblockTpp } from "../../entities/tpp/api";
import { describeError } from "../../shared/api/errors";
import { queryKeys } from "../../shared/api/queryKeys";
import { formatDateTime } from "../../shared/lib/format";
import { tppStatusLabel } from "../../shared/lib/risk";
import { ErrorBlock, LoadingBlock } from "../../shared/ui/StateBlocks";

export function TppClientsPage() {
  const queryClient = useQueryClient();
  const tppQuery = useQuery({ queryKey: queryKeys.tppClients(0, 50), queryFn: () => getTppClients(0, 50) });
  const unblockMutation = useMutation({
    mutationFn: unblockTpp,
    onSuccess: async () => {
      await queryClient.invalidateQueries({ queryKey: ["tpp"] });
      await queryClient.invalidateQueries({ queryKey: queryKeys.dashboardSummary });
    }
  });

  if (tppQuery.isLoading) {
    return <LoadingBlock />;
  }
  if (tppQuery.isError) {
    return <ErrorBlock detail={describeError(tppQuery.error)} />;
  }

  return (
    <section className="panel">
      <div className="panel-header">
        <div>
          <h2>TPP клиенты</h2>
          <p>Реестр партнеров и состояние блокировок</p>
        </div>
      </div>
      <div className="table-wrap">
        <table>
          <thead>
            <tr>
              <th>Client ID</th>
              <th>Организация</th>
              <th>Статус</th>
              <th>Инцидентов</th>
              <th>Последний инцидент</th>
              <th>Блокировка до</th>
              <th />
            </tr>
          </thead>
          <tbody>
            {tppQuery.data!.content.map((client) => (
              <tr key={client.clientId}>
                <td className="mono accent">{client.clientId}</td>
                <td>{client.orgName ?? client.clientId}</td>
                <td><span className={`badge ${client.status.toLowerCase()}`}>{tppStatusLabel(client.status)}</span></td>
                <td>{client.incidentCount}</td>
                <td>{formatDateTime(client.lastIncidentAt)}</td>
                <td>{client.currentlyBlocked ? formatDateTime(client.activeBlockExpiresAt) : "нет активной блокировки"}</td>
                <td>
                  <button className="button button-small" disabled={!client.currentlyBlocked || unblockMutation.isPending} onClick={() => unblockMutation.mutate(client.clientId)}>
                    Разблокировать
                  </button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </section>
  );
}
