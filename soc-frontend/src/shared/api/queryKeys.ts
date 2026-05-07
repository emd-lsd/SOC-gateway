export const queryKeys = {
  dashboardSummary: ["dashboard", "summary"] as const,
  dashboardTimeseries: (metric: string, period: string) => ["dashboard", "timeseries", metric, period] as const,
  incidents: (query: unknown) => ["incidents", query] as const,
  incident: (incidentId: string) => ["incident", incidentId] as const,
  tppClients: (page: number, size: number) => ["tpp", page, size] as const,
  tppStatus: (tppId: string) => ["tpp", tppId, "status"] as const,
  runtimeSettings: ["settings", "runtime"] as const,
  users: ["admin", "users"] as const
};
