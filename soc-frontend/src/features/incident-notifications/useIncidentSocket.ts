import { Client } from "@stomp/stompjs";
import { useQueryClient } from "@tanstack/react-query";
import { useEffect, useState } from "react";
import { mapIncidentNotification } from "../../entities/incident/mappers";
import type { IncidentNotification } from "../../entities/incident/model";
import { queryKeys } from "../../shared/api/queryKeys";
import { env } from "../../shared/config/env";

export function useIncidentSocket(enabled: boolean) {
  const queryClient = useQueryClient();
  const [lastNotification, setLastNotification] = useState<IncidentNotification | null>(null);
  const [connected, setConnected] = useState(false);

  useEffect(() => {
    if (!enabled) {
      return;
    }

    const client = new Client({
      brokerURL: env.wsUrl,
      reconnectDelay: 5000,
      onConnect: () => {
        setConnected(true);
        client.subscribe("/topic/incidents", (message) => {
          const notification = mapIncidentNotification(JSON.parse(message.body));
          setLastNotification(notification);
          queryClient.invalidateQueries({ queryKey: ["incidents"] });
          queryClient.invalidateQueries({ queryKey: ["tpp"] });
          queryClient.invalidateQueries({ queryKey: queryKeys.dashboardSummary });
          queryClient.invalidateQueries({ queryKey: queryKeys.incident(notification.incidentId) });
        });
      },
      onWebSocketClose: () => setConnected(false),
      onStompError: () => setConnected(false)
    });

    client.activate();
    return () => {
      void client.deactivate();
    };
  }, [enabled, queryClient]);

  useEffect(() => {
    if (!lastNotification) {
      return;
    }
    const timeoutId = window.setTimeout(() => setLastNotification(null), 7000);
    return () => window.clearTimeout(timeoutId);
  }, [lastNotification]);

  return { connected, lastNotification, clearNotification: () => setLastNotification(null) };
}
