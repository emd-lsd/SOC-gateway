import { env } from "../config/env";
import { getAuthToken } from "../../entities/auth/session";

type RequestOptions = RequestInit & {
  query?: Record<string, string | number | boolean | undefined | null>;
};

export class HttpError extends Error {
  constructor(
    message: string,
    public readonly status: number,
    public readonly body: unknown
  ) {
    super(message);
  }
}

export async function requestJson<T>(path: string, options: RequestOptions = {}): Promise<T> {
  const url = buildUrl(path, options.query);
  if (import.meta.env.DEV) {
    console.info("[SOC UI] API request", options.method ?? "GET", url);
  }
  const response = await fetch(url, {
    ...options,
    headers: buildHeaders(options.headers)
  });

  const text = await response.text();
  const body = text ? safeParseJson(text) : null;
  if (!response.ok) {
    if (import.meta.env.DEV) {
      console.error("[SOC UI] API request failed", options.method ?? "GET", url, response.status, body);
    }
    throw new HttpError(`HTTP ${response.status}`, response.status, body);
  }
  if (import.meta.env.DEV) {
    console.info("[SOC UI] API response", options.method ?? "GET", url, response.status);
  }
  return body as T;
}

function buildHeaders(headers?: HeadersInit) {
  const result = new Headers(headers);
  result.set("Content-Type", "application/json");
  const token = getAuthToken();
  if (token) {
    result.set("Authorization", `Bearer ${token}`);
  }
  return result;
}

function buildUrl(path: string, query?: RequestOptions["query"]) {
  const url = new URL(`${env.apiBaseUrl}${path}`, window.location.origin);
  Object.entries(query ?? {}).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== "") {
      url.searchParams.set(key, String(value));
    }
  });
  return url.toString();
}

function safeParseJson(text: string) {
  try {
    return JSON.parse(text);
  } catch {
    return text;
  }
}
