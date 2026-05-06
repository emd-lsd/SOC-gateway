export type IncidentStatus =
  | "RECEIVED"
  | "VERDICT_READY"
  | "RESPONSE_PROPOSED"
  | "BLOCKED"
  | "LLM_FAILED"
  | "FALSE_POSITIVE"
  | "RESOLVED";

export type RiskLevel = "LOW" | "MEDIUM" | "HIGH" | "CRITICAL";

export type IncidentListItem = {
  incidentId: string;
  tppId: string;
  status: IncidentStatus;
  eventTimestamp: string;
  trippedMetric: string;
  currentWindowValue: number | null;
  robustZScore: number | null;
};

export type IncidentDetails = {
  incident: {
    incidentId: string;
    tppId: string;
    status: IncidentStatus;
    eventTimestamp: string | null;
    windowStart: string | null;
    windowEnd: string | null;
    trippedMetric: string;
    baselineMedian: number | null;
    baselineMad: number | null;
    currentWindowValue: number | null;
    robustZScore: number | null;
    threshold: number | null;
    algorithm: string | null;
    historyWindowsCount: number | null;
    recentEndpointsAccessed: unknown;
    rawIncident: unknown;
  };
  verdict: {
    provider: string;
    model: string;
    riskLevel: RiskLevel;
    confidenceScore: number;
    attackType: string | null;
    recommendedAction: string;
    blockTtlSeconds: number | null;
    reasoningText: string | null;
    reasoningSummary: string | null;
    operatorNote: string | null;
    structuredOutput: unknown;
    createdAt: string | null;
  } | null;
  response: {
    actionTaken: string;
    status: string;
    source: string;
    redisKey: string | null;
    blockTtlSec: number | null;
    reason: string | null;
    executedAt: string | null;
    expiresAt: string | null;
    createdAt: string | null;
  } | null;
  tppCurrentlyBlocked: boolean;
  tppBlockTtlSeconds: number | null;
};

export type IncidentNotification = {
  type: string;
  incidentId: string;
  tppId: string;
  riskLevel: RiskLevel;
  recommendedAction: string;
  createdAt: string;
};

export type DashboardSummary = {
  totalIncidents: number;
  activeIncidents: number;
  criticalIncidents: number;
  blockedTpp: number;
  lastIncidentAt: string | null;
  systemStatus: string;
};
