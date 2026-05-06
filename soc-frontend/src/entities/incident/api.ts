import { requestJson } from "../../shared/api/httpClient";
import type { PageResponse } from "../common/model";
import type { DashboardMetric, DashboardPeriod, DashboardSummary, DashboardTimeseries, IncidentDetails, IncidentListItem, IncidentQuery } from "./model";

export function getDashboardSummary() {
  return requestJson<DashboardSummary>("/api/dashboard/summary");
}

export function getDashboardTimeseries(metric: DashboardMetric, period: DashboardPeriod) {
  return requestJson<DashboardTimeseries>("/api/dashboard/timeseries", {
    query: { metric, period }
  });
}

export function getIncidents(query: IncidentQuery = {}) {
  return requestJson<PageResponse<IncidentListItem>>("/api/incidents", {
    query: { page: 0, size: 20, ...query }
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
