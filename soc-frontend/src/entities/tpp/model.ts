export type TppClient = {
  clientId: string;
  orgName: string | null;
  status: string;
  registeredAt: string | null;
  updatedAt: string | null;
  incidentCount: number;
  lastIncidentAt: string | null;
  activeBlockExpiresAt: string | null;
  currentlyBlocked: boolean;
  currentBlockTtlSeconds: number | null;
};

export type TppStatus = {
  tppId: string;
  status: string;
};
