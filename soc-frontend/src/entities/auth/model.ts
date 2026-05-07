export type UserRole = "ADMIN" | "OPERATOR";

export type CurrentUser = {
  id: string;
  username: string;
  role: UserRole;
  createdAt: string;
};

export type LoginResponse = {
  token: string;
  tokenType: "Bearer";
  expiresInSeconds: number;
  user: CurrentUser;
};

export type CreateUserRequest = {
  username: string;
  password: string;
  role: UserRole;
};
