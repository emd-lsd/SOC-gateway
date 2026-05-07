import { requestJson } from "../../shared/api/httpClient";
import type { CreateUserRequest, CurrentUser, LoginResponse } from "./model";

export function loginRequest(username: string, password: string) {
  return requestJson<LoginResponse>("/api/auth/login", {
    method: "POST",
    body: JSON.stringify({ username, password })
  });
}

export function getCurrentUser() {
  return requestJson<CurrentUser>("/api/auth/me");
}

export function getUsers() {
  return requestJson<CurrentUser[]>("/api/admin/users");
}

export function createUser(request: CreateUserRequest) {
  return requestJson<CurrentUser>("/api/admin/users", {
    method: "POST",
    body: JSON.stringify(request)
  });
}
