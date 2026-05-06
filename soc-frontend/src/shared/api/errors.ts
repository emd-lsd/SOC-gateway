import { HttpError } from "./httpClient";

type ApiErrorBody = {
  error?: string;
  message?: string;
  path?: string;
};

export function describeError(error: unknown) {
  if (error instanceof HttpError) {
    const body = error.body as ApiErrorBody | string | null;
    if (body && typeof body === "object") {
      return `${error.status}: ${body.error ?? "API_ERROR"}${body.message ? ` - ${body.message}` : ""}`;
    }
    return `${error.status}: ${typeof body === "string" ? body : error.message}`;
  }
  return error instanceof Error ? error.message : "Unknown error";
}
