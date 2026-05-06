import { requestJson } from "../../shared/api/httpClient";
import type { PageResponse } from "../common/model";
import type { TppClient, TppStatus } from "./model";

export function getTppClients(page = 0, size = 20) {
  return requestJson<PageResponse<TppClient>>("/api/tpp", {
    query: { page, size }
  });
}

export function getTppStatus(tppId: string) {
  return requestJson<TppStatus>(`/api/tpp/${encodeURIComponent(tppId)}/status`);
}

export function unblockTpp(tppId: string) {
  return requestJson<TppStatus>(`/api/tpp/${encodeURIComponent(tppId)}/unblock`, {
    method: "POST"
  });
}
