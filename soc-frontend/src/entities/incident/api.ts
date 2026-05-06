import { requestJson } from "../../shared/api/httpClient";
import type { PageResponse } from "../common/model";
import type { DashboardSummary, IncidentDetails, IncidentListItem } from "./model";

export function getDashboardSummary() {
  return requestJson<DashboardSummary>("/api/dashboard/summary");
}

export function getIncidents(page = 0, size = 20) {
  return requestJson<PageResponse<IncidentListItem>>("/api/incidents", {
    query: { page, size }
  });
}

export function getIncident(incidentId: string) {
  return requestJson<IncidentDetails>(`/api/incidents/${encodeURIComponent(incidentId)}`);
}

export function markFalsePositive(incidentId: string, comment: string) {
  return requestJson<IncidentListItem>(`/api/incidents/${encodeURIComponent(incidentId)}/false-positive`, {
    method: "POST",
    query: { comment }
  });
}

export function confirmIncidentBlock(incidentId: string, actor: string, comment: string) {
  return requestJson<IncidentDetails>(`/api/incidents/${encodeURIComponent(incidentId)}/block`, {
    method: "POST",
    query: { actor, comment }
  });
}
