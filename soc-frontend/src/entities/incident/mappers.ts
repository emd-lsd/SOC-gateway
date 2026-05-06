import type { IncidentNotification } from "./model";

type RawIncidentNotification = {
  type: string;
  incident_id: string;
  tpp_id: string;
  risk_level: IncidentNotification["riskLevel"];
  recommended_action: string;
  created_at: string;
};

export function mapIncidentNotification(payload: RawIncidentNotification): IncidentNotification {
  return {
    type: payload.type,
    incidentId: payload.incident_id,
    tppId: payload.tpp_id,
    riskLevel: payload.risk_level,
    recommendedAction: payload.recommended_action,
    createdAt: payload.created_at
  };
}
