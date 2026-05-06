import { useMutation, useQueryClient } from "@tanstack/react-query";
import { useNavigate } from "react-router-dom";
import { confirmIncidentBlock, markFalsePositive } from "../../entities/incident/api";
import type { IncidentDetails } from "../../entities/incident/model";
import { unblockTpp } from "../../entities/tpp/api";
import { useAuth } from "../../app/providers/AuthProvider";
import { queryKeys } from "../../shared/api/queryKeys";

export function IncidentActions({ details }: { details: IncidentDetails }) {
  const { user } = useAuth();
  const queryClient = useQueryClient();
  const navigate = useNavigate();
  const incidentId = details.incident.incidentId;
  const tppId = details.incident.tppId;

  const invalidate = async () => {
    await queryClient.invalidateQueries({ queryKey: queryKeys.incident(incidentId) });
    await queryClient.invalidateQueries({ queryKey: ["incidents"] });
    await queryClient.invalidateQueries({ queryKey: ["tpp"] });
    await queryClient.invalidateQueries({ queryKey: queryKeys.dashboardSummary });
  };

  const confirmBlock = useMutation({
    mutationFn: () => confirmIncidentBlock(incidentId, user?.username ?? "SOC_OPERATOR", "Блокировка подтверждена оператором SOC"),
    onSuccess: invalidate
  });

  const falsePositive = useMutation({
    mutationFn: () => markFalsePositive(incidentId, "Отмечено оператором как ложное срабатывание"),
    onSuccess: async () => {
      await invalidate();
      navigate("/incidents");
    }
  });

  const unblock = useMutation({
    mutationFn: () => unblockTpp(tppId),
    onSuccess: invalidate
  });

  const blockDisabled = details.incident.status === "BLOCKED" || details.tppCurrentlyBlocked || confirmBlock.isPending;
  const blockButtonText = blockDisabled && !confirmBlock.isPending
    ? "Блокировка уже активна"
    : "Подтвердить блокировку";

  return (
    <div className="action-stack">
      <button className="button button-critical" disabled={blockDisabled} onClick={() => confirmBlock.mutate()}>
        {blockButtonText}
      </button>
      <button className="button button-secondary" disabled={falsePositive.isPending} onClick={() => falsePositive.mutate()}>
        Отметить как ложное срабатывание
      </button>
      <button className="button button-muted" disabled={unblock.isPending} onClick={() => unblock.mutate()}>
        Снять блокировку TPP
      </button>
    </div>
  );
}
