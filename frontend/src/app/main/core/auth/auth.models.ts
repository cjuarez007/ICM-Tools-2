export interface SessionStartRequest {
  model: string;
  user: string;
  key: string;
}

export interface AuthenticatedUser {
  model: string;
  email: string;
}