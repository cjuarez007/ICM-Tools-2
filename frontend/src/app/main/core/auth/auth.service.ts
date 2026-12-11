import { Injectable, signal } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';

import {
  SessionStartRequest,
  AuthenticatedUser,
} from './auth.models';

@Injectable({
  providedIn: 'root'
})
export class AuthService {

  private readonly currentUser = signal<AuthenticatedUser | null>(null);

  readonly user = this.currentUser.asReadonly();

  setUser(user: AuthenticatedUser): void {
    this.currentUser.set(user);
  }

  clearUser(): void {
    this.currentUser.set(null);
  }


  private readonly apiUrl = '/api/auth';

  constructor(private readonly http: HttpClient) {}

  getCsrf(): Observable<void> {
    return this.http.get<void>(`${this.apiUrl}/csrf`);
  }

  startSession(
    request: SessionStartRequest,
  ): Observable<void> {
    return this.http.post<void>(
      `${this.apiUrl}/session`,
      request,
    );
  }

  getCurrentUser(): Observable<AuthenticatedUser> {
    return this.http.get<AuthenticatedUser>(
      `${this.apiUrl}/me`,
    );
  }
}