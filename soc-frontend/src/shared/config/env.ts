export const env = {
  apiBaseUrl: import.meta.env.VITE_SOC_API_URL ?? "",
  wsUrl: import.meta.env.VITE_SOC_WS_URL ?? "ws://localhost:8081/ws/incidents"
};
