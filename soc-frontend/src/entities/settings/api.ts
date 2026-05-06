import { requestJson } from "../../shared/api/httpClient";
import type { RuntimeSettings } from "./model";

export function getRuntimeSettings() {
  return requestJson<RuntimeSettings>("/api/settings/runtime");
}
