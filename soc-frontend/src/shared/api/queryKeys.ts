export const queryKeys = {
  dashboardSummary: ["dashboard", "summary"] as const,
  incidents: (page: number, size: number) => ["incidents", page, size] as const,
  incident: (incidentId: string) => ["incident", incidentId] as const,
  tppClients: (page: number, size: number) => ["tpp", page, size] as const,
  tppStatus: (tppId: string) => ["tpp", tppId, "status"] as const,
  runtimeSettings: ["settings", "runtime"] as const
};
